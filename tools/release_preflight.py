"""Generate release notes and verify APK identity with Android SDK tools."""

import argparse
from dataclasses import asdict, dataclass
import hashlib
import html
import json
import os
from pathlib import Path
import re
import subprocess
import sys


REPOSITORY = "https://github.com/toaster42/GlidePad"
COMMIT = re.compile(r"[0-9a-f]{40}")
SHA256 = re.compile(r"[0-9a-f]{64}")
TAG = re.compile(r"v[0-9]+[.][0-9]+[.][0-9]+(?:[-+][0-9A-Za-z.-]+)?")


class ReleaseError(ValueError):
    pass


@dataclass(frozen=True)
class AndroidVersion:
    package: str
    version_code: int
    version_name: str


@dataclass(frozen=True)
class Baseline:
    tag: str
    package: str
    version_code: int
    signer_sha256: str


@dataclass(frozen=True)
class ApkEvidence:
    version: AndroidVersion
    signer_sha256: str
    apk_sha256: str


def command(args):
    try:
        return subprocess.run(
            args, check=True, capture_output=True, encoding="utf-8", errors="replace", timeout=60
        ).stdout.strip()
    except (OSError, subprocess.SubprocessError) as exc:
        raise ReleaseError(f"{Path(args[0]).name} command failed") from exc


def git(root, *args):
    return command(["git", "-C", str(root), *args])


def checked_commit(root, value):
    if not COMMIT.fullmatch(value):
        raise ReleaseError("Candidate must be a full Git commit SHA")
    if git(root, "rev-parse", "--verify", f"{value}^{{commit}}") != value:
        raise ReleaseError("Candidate must identify a commit")
    return value


def android_version(root, candidate):
    source = git(root, "show", f"{checked_commit(root, candidate)}:app/build.gradle.kts")
    # The app declares literal fields. Reject ambiguous or computed values.
    fields = []
    for key, value in (("applicationId", r'"([^"\r\n]+)"'),
                       ("versionCode", r"([0-9]+)"), ("versionName", r'"([^"\r\n]+)"')):
        matches = re.findall(rf"(?m)^\s*{key}\s*=\s*{value}\s*(?://[^\n]*)?$", source)
        if len(matches) != 1:
            raise ReleaseError(f"Expected one literal {key} in app/build.gradle.kts")
        fields.append(matches[0])
    return AndroidVersion(fields[0], int(fields[1]), fields[2])


def release_notes(root, base_tag, candidate):
    if not TAG.fullmatch(base_tag):
        raise ReleaseError("Base must be a version tag")
    base = git(root, "rev-parse", "--verify", f"refs/tags/{base_tag}^{{commit}}")
    version = android_version(root, candidate)
    try:
        git(root, "merge-base", "--is-ancestor", base, candidate)
    except ReleaseError as exc:
        raise ReleaseError("Base tag must be an ancestor of the candidate") from exc
    history = git(root, "log", "--first-parent", "--reverse", "--format=%H%x00%s", f"{base}..{candidate}")
    prs, other = {}, []
    for line in history.splitlines():
        commit, subject = line.split("\0", 1)
        match = re.match(r"Merge pull request #([0-9]+)\b", subject) or re.search(r"\(#([0-9]+)\)$", subject)
        if match:
            number = match[1]
            if number not in prs:
                added = git(root, "diff", "--diff-filter=A", "--name-only", f"{commit}^1", commit,
                            "--", "factory/specs/")
                specs = [f"[{Path(path).stem}]({REPOSITORY}/blob/{candidate}/{path})"
                         for path in added.splitlines() if re.fullmatch(r"factory/specs/SPEC-[0-9]+-[a-z0-9-]+\.md", path)]
                if subject.startswith("Merge pull request "):
                    body = git(root, "show", "-s", "--format=%b", commit).splitlines()
                    title = html.escape(body[0].strip()) if body else f"PR #{number}"
                else:
                    title = html.escape(subject[:match.start()].strip())
                prs[number] = f"- {title} ([#{number}]({REPOSITORY}/pull/{number}))"
                if specs:
                    prs[number] += " · " + ", ".join(specs)
        else:
            other.append(f"- {html.escape(subject)} ([`{commit[:7]}`]({REPOSITORY}/commit/{commit}))")
    sections = [
        "# GlidePad release preview",
        f"Base: [`{base_tag}`]({REPOSITORY}/tree/{base_tag}) at `{base}`",
        f"Candidate commit: `{candidate}`",
        f"Package: `{version.package}`\nVersion name: `{version.version_name}`\nVersion code: `{version.version_code}`",
        f"[Compare this candidate with {base_tag}]({REPOSITORY}/compare/{base}...{candidate})",
    ]
    if prs:
        sections.append("## Merged pull requests\n\n" + "\n".join(prs.values()))
    if other:
        sections.append("## Other commits\n\n" + "\n".join(other))
    if not history:
        sections.append("No commits since the base tag.")
    return "\n\n".join(sections) + "\n"


def read_baseline(path):
    try:
        value = Baseline(**json.loads(path.read_text(encoding="utf-8")))
        if (not TAG.fullmatch(value.tag) or not value.package or type(value.version_code) is not int
                or value.version_code <= 0 or not SHA256.fullmatch(value.signer_sha256)):
            raise ValueError("Invalid baseline fields")
        return value
    except (OSError, ValueError, TypeError) as exc:
        raise ReleaseError("Missing or invalid published APK baseline") from exc


def require_signing(env):
    for key in ("KEYSTORE_BASE64", "STORE_PASSWORD", "KEY_PASSWORD"):
        if not env.get(key, "").strip():
            raise ReleaseError(f"Release signing requires {key}")


def file_sha256(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def inspect_apk(apk, apksigner, aapt2, *, run=command):
    signer_output = run([apksigner, "verify", "--print-certs", str(apk)])
    signers = re.findall(r"(?mi)^Signer #[0-9]+ certificate SHA-256 digest:\s*([0-9a-f]{64})\s*$",
                         signer_output)
    if len(signers) != 1:
        raise ReleaseError("Expected exactly one verified APK signer")
    badging = run([aapt2, "dump", "badging", str(apk)])
    package = re.search(r"(?m)^package: name='([^']+)' versionCode='([0-9]+)' versionName='([^']*)'", badging)
    if not package:
        raise ReleaseError("APK package or version fields could not be read")
    version = AndroidVersion(package[1], int(package[2]), package[3])
    return ApkEvidence(version, signers[0].lower(), file_sha256(apk))


def check_upgrade(evidence, baseline, candidate):
    version = evidence.version
    if version.package != baseline.package:
        raise ReleaseError("APK package differs from the published package")
    if evidence.signer_sha256 != baseline.signer_sha256:
        raise ReleaseError("APK signer differs from the published signer")
    if version.version_code <= baseline.version_code:
        raise ReleaseError("APK version code must increase for an upgrade")
    if version != candidate:
        raise ReleaseError("APK package or version differs from the candidate commit")


def write_evidence(path, candidate, base, notes, evidence):
    value = {"candidate": candidate, "base": base, "notes_sha256": file_sha256(notes), **asdict(evidence)}
    path.write_text(json.dumps(value, indent=2, sort_keys=True) + "\n", encoding="utf-8")


def check_bundle(evidence_path, candidate, notes, apk):
    evidence = json.loads(evidence_path.read_text(encoding="utf-8"))
    if evidence.get("candidate") != candidate:
        raise ReleaseError("Release bundle belongs to another candidate")
    if evidence.get("notes_sha256") != file_sha256(notes):
        raise ReleaseError("Release notes do not match verification evidence")
    if evidence.get("apk_sha256") != file_sha256(apk):
        raise ReleaseError("APK does not match verification evidence")


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    actions = parser.add_subparsers(dest="action", required=True)
    notes = actions.add_parser("notes")
    notes.add_argument("--base", required=True)
    notes.add_argument("--candidate", required=True)
    notes.add_argument("--output", type=Path, required=True)
    actions.add_parser("require-signing")
    verify = actions.add_parser("verify")
    bundle = actions.add_parser("check-bundle")
    for action in (verify, bundle):
        action.add_argument("--candidate", required=True)
        action.add_argument("--apk", type=Path, required=True)
        action.add_argument("--notes", type=Path, required=True)
        action.add_argument("--evidence", type=Path, required=True)
    verify.add_argument("--baseline", type=Path, required=True)
    verify.add_argument("--apksigner", default="apksigner")
    verify.add_argument("--aapt2", default="aapt2")
    args = parser.parse_args(argv)
    root = Path.cwd()
    try:
        if args.action == "notes":
            args.output.write_text(release_notes(root, args.base, args.candidate), encoding="utf-8", newline="\n")
        elif args.action == "require-signing":
            require_signing(os.environ)
        elif args.action == "verify":
            baseline = read_baseline(args.baseline)
            expected_notes = release_notes(root, baseline.tag, args.candidate)
            if args.notes.read_text(encoding="utf-8") != expected_notes:
                raise ReleaseError("Release notes do not match candidate and base")
            evidence = inspect_apk(args.apk, args.apksigner, args.aapt2)
            print(json.dumps(asdict(evidence), indent=2))
            check_upgrade(evidence, baseline, android_version(root, args.candidate))
            write_evidence(args.evidence, args.candidate, baseline.tag, args.notes, evidence)
        else:
            check_bundle(args.evidence, args.candidate, args.notes, args.apk)
    except (OSError, ValueError, TypeError) as exc:
        print(f"Release preflight failed: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

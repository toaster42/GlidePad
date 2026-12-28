# SPEC-007 recovery test matrix

The checkpoint at f964638 passed 100 JVM tests. Preserve the original deferred receipt as history. Run local tests only.

| Criteria | Stimulus | Expected result | Coverage |
|---|---|---|---|
| AC-1 | Unsupported profile, radio off, denied grant, registration rejected | Distinct status, no pairing or enabled hosts | Manager and panel |
| AC-1 | Grant or return from system pairing, refresh empty list | Replace rows in place without initiating a connection | Enumeration and Compose |
| AC-1 | Permission revoked while reading names | Discard partial results and clear input | Fake enumeration |
| AC-2 | Rejection, 15-second timeout, retry, cancel | One explicit attempt, stale success ignored | HidSessionTest and Compose |
| AC-3 | Switch two same-name hosts, delay A disconnect | Release held input first, wait for A, then allow B | HidLinkTest |
| AC-4 | Leave Bluetooth, drop profile or clear owner | Block output, preserve Wi-Fi or simulator status | BluetoothHidManagerTest and HidLinkTest |
| AC-5 | Open panel, select host, disconnect, retry | Header agrees with panel, active and busy controls disabled | Compose |
| AC-6 | Debug build, full JVM including P-04, syntax, sync and offline contracts | All pass without hardware | Local verification |

Physical pairing, radio cycling and two-host input delivery remain separate.

package com.example

import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.service.authResult
import com.example.service.finishSignOut
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class AuthLifecycleTest {
    @Test fun cleanupFailureLeavesTheSessionCleared() = runTest {
        var account: String? = "A"
        var signedOut = false
        val result = finishSignOut({ signedOut = true }, { account = null }) {
            assertTrue(signedOut)
            assertNull(account)
            throw IllegalStateException("Credential cleanup failed")
        }
        assertTrue(result.isFailure)
        assertNull(account)
    }

    @Test fun credentialDismissalIsPreservedAndCoroutineCancellationPropagates() = runTest {
        val dismissal = GetCredentialCancellationException()
        assertSame(dismissal, authResult<Unit> { throw dismissal }.exceptionOrNull())
        val cancellation = CancellationException("Cancelled")
        val caught = try {
            authResult<Unit> { throw cancellation }
            null
        } catch (e: CancellationException) {
            e
        }
        assertSame(cancellation, caught)
    }
}

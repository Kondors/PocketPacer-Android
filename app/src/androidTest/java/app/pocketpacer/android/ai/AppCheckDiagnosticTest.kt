package app.pocketpacer.android.ai

import com.google.firebase.FirebaseException
import org.junit.Assert.*
import org.junit.Test
import java.net.UnknownHostException

class AppCheckDiagnosticTest {
    @Test fun distinguishesRejectedTokensWithoutExposingPrivateMessages() {
        val result = DeviceAiDiagnostics.describeCloud(
            CloudAppCheckFailure(FirebaseException("Error returned from API. code: 403 body: PRIVATE_TOKEN")))
        assertTrue(result.contains("APP_CHECK_REJECTED_403"))
        assertFalse(result.contains("PRIVATE_TOKEN"))
        val offline = DeviceAiDiagnostics.describeCloud(CloudAppCheckFailure(UnknownHostException("PRIVATE_HOST")))
        assertTrue(offline.contains("APP_CHECK_TOKEN_FAILED"))
        assertFalse(offline.contains("PRIVATE_HOST"))
    }
}

package com.example.aulavirtualr.data

import com.example.aulavirtualr.data.mock.MockAulaRepository
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryProviderTest {
    @Test fun loginCompletionCanCompareWithDemoRepositoryOnFirstAccess() {
        val initial = RepositoryProvider.repository
        RepositoryProvider.onLoginSuccess()
        RepositoryProvider.useMock()
        assertTrue(initial is MockAulaRepository)
        assertSame(initial, RepositoryProvider.repository)
    }
}

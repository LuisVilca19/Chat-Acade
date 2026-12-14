package com.example.aulavirtualr.data

import android.content.Context
import com.example.aulavirtualr.data.local.SavedAccount
import com.example.aulavirtualr.data.local.TokenStore
import com.example.aulavirtualr.data.mock.MockAulaRepository
import com.example.aulavirtualr.data.remote.sigeun.SigeunApi
import com.example.aulavirtualr.data.repository.AulaRepository
import com.example.aulavirtualr.data.repository.SigeunAulaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

object RepositoryProvider {

    private lateinit var tokenStore: TokenStore
    private lateinit var sigeunRepository: AulaRepository
    private lateinit var mockRepository: AulaRepository
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var dashboard: DashboardStore
        private set

    var repository: AulaRepository = MockAulaRepository()
        private set

    fun init(context: Context) {
        if (::tokenStore.isInitialized) return
        tokenStore = TokenStore(context.applicationContext)
        sigeunRepository = SigeunAulaRepository(
            api = SigeunApi(tokenStore),
            tokenStore = tokenStore
        )
        mockRepository = MockAulaRepository()
        repository = sigeunRepository
        dashboard = DashboardStore(repositoryProvider = { repository }, scope = appScope)
    }

    fun useMock() {
        repository = mockRepository
        if (::dashboard.isInitialized) dashboard.reset()
    }

    fun useSigeun() {
        repository = sigeunRepository
        if (::dashboard.isInitialized) dashboard.reset()
    }

    fun isLoggedIn(): Boolean = ::tokenStore.isInitialized && tokenStore.isValid()

    fun logout() {
        if (::tokenStore.isInitialized) tokenStore.clearSession()
        repository = sigeunRepository
        if (::dashboard.isInitialized) dashboard.reset()
    }

    fun onLoginSuccess() {
        if (::dashboard.isInitialized) dashboard.reset()
    }

    fun period(): Int = if (::tokenStore.isInitialized) tokenStore.period() else 20262

    fun dni(): String? = if (::tokenStore.isInitialized) tokenStore.dni() else null

    fun entrySoundEnabled(): Boolean =
        if (::tokenStore.isInitialized) tokenStore.entrySoundEnabled() else true

    fun setEntrySoundEnabled(enabled: Boolean) {
        if (::tokenStore.isInitialized) tokenStore.setEntrySoundEnabled(enabled)
    }

    fun themeMode(): String =
        if (::tokenStore.isInitialized) tokenStore.themeMode() else "system"

    fun setThemeMode(mode: String) {
        if (::tokenStore.isInitialized) tokenStore.setThemeMode(mode)
    }

    fun serverUrl(): String =
        if (::tokenStore.isInitialized) tokenStore.serverUrl() else ""

    fun setServerUrl(url: String) {
        if (::tokenStore.isInitialized) tokenStore.setServerUrl(url)
    }

    fun serverToken(): String =
        if (::tokenStore.isInitialized) tokenStore.serverToken() else ""

    fun setServerToken(token: String) {
        if (::tokenStore.isInitialized) tokenStore.setServerToken(token)
    }

    fun savedAccounts(): List<SavedAccount> =
        if (::tokenStore.isInitialized) tokenStore.savedAccounts() else emptyList()

    fun saveAccount(dni: String, password: String? = null) {
        if (::tokenStore.isInitialized) tokenStore.saveAccount(dni, password)
    }

    fun forgetAccount(dni: String) {
        if (::tokenStore.isInitialized) tokenStore.forgetAccount(dni)
    }

    fun forgetAllAccounts() {
        if (::tokenStore.isInitialized) tokenStore.forgetAllAccounts()
    }

    fun isRememberPromptDismissed(dni: String): Boolean =
        if (::tokenStore.isInitialized) {
            tokenStore.isRememberPromptDismissed(dni)
        } else {
            false
        }

    fun dismissRememberPrompt(dni: String) {
        if (::tokenStore.isInitialized) tokenStore.dismissRememberPrompt(dni)
    }

    fun clearRememberPromptDismissed(dni: String) {
        if (::tokenStore.isInitialized) tokenStore.clearRememberPromptDismissed(dni)
    }

    fun displayName(): String =
        if (::tokenStore.isInitialized) {
            tokenStore.fullName()
                ?.toDisplayName()
                ?.takeIf { it.isNotBlank() }
                ?: "estudiante"
        } else {
            "estudiante"
        }
}

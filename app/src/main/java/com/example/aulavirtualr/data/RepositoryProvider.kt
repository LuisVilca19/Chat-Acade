package com.example.aulavirtualr.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.aulavirtualr.data.local.db.TrazoDatabase
import kotlinx.coroutines.flow.MutableStateFlow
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
    private val mockRepository: AulaRepository = MockAulaRepository()
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var dashboard: DashboardStore
        private set

    var repository: AulaRepository = mockRepository
        private set

    private lateinit var database: TrazoDatabase
    private val network = MutableStateFlow(true)
    val online: kotlinx.coroutines.flow.StateFlow<Boolean> = network
    val local: AcademicCache? get() = (repository as? SigeunAulaRepository)?.cache

    private fun renewRepository() {
        local?.active = false
        val account = tokenStore.persId()
        val cache = if (account > 0) AcademicCache(database.academicDao(),
            "$account/${tokenStore.period()}", { network.value }) else null
        sigeunRepository = SigeunAulaRepository(SigeunApi(tokenStore), tokenStore, cache)
        repository = sigeunRepository
    }

    fun init(context: Context) {
        if (::tokenStore.isInitialized) return
        LoadTrace.init(context.applicationInfo)
        tokenStore = TokenStore(context.applicationContext)
        database = TrazoDatabase.get(context)
        renewRepository()
        val manager = context.getSystemService(ConnectivityManager::class.java)
        network.value = manager.getNetworkCapabilities(manager.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            @Volatile
            private var current: Network? = null

            private fun update(validated: Boolean) {
                val previous = network.value
                network.value = validated
                if (!previous && validated && ::dashboard.isInitialized && isLoggedIn()) {
                    dashboard.refresh(force = true)
                }
            }

            override fun onAvailable(n: Network) {
                current = n
                update(manager.getNetworkCapabilities(n)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
            }

            override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
                current = n
                update(caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
            }

            override fun onLost(n: Network) {
                if (current == n || manager.activeNetwork == null) {
                    current = null
                    update(false)
                }
            }
        })
        dashboard = DashboardStore(repositoryProvider = { repository }, scope = appScope)
    }

    fun useMock() {
        local?.active = false
        repository = mockRepository
        if (::dashboard.isInitialized) dashboard.reset()
    }

    fun useSigeun() {
        renewRepository()
        if (::dashboard.isInitialized) dashboard.reset()
    }

    fun isLoggedIn(): Boolean = ::tokenStore.isInitialized && tokenStore.isValid()

    fun logout() {
        if (::tokenStore.isInitialized) tokenStore.clearSession()
        renewRepository()
        if (::dashboard.isInitialized) dashboard.reset()
    }

    fun onLoginSuccess() {
        if (repository !== mockRepository) renewRepository()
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

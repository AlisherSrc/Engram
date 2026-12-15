package com.example.engram

import com.example.engram.data.local.InMemorySessionStore
import com.example.engram.data.repository.FakeAuthRepository
import com.example.engram.data.repository.FakeQuotesRepository
import com.example.engram.data.repository.FakeSyncRepository
import com.example.engram.data.repository.InMemoryEngramRepository
import com.example.engram.model.CachedQuotesBundle
import com.example.engram.model.ConstantCategory
import com.example.engram.model.RemoteQuote
import com.example.engram.model.UserRole
import com.example.engram.viewmodel.AuthViewModel
import com.example.engram.viewmodel.DiscoverQuotesUiState
import com.example.engram.viewmodel.PresqueVuViewModel
import com.example.engram.worker.NoOpWorkScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * End-Term Unit Tests verifying:
 * - Guest vs Authenticated role transitions and restricted sync protection
 * - Sign-Up input validation, Sign-In, Logout, and session persistence across restarts
 * - Remote profile fetch/update and 401 session-expiration handling
 * - Bidirectional Cloud Memory Palace sync & restore
 * - WorkManager scheduler delegation
 * - Offline Room-cached Discover Quotes fallback when network is unavailable
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthAndSyncViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private lateinit var sessionStore: InMemorySessionStore
    private lateinit var engramRepo: InMemoryEngramRepository
    private lateinit var authRepo: FakeAuthRepository
    private lateinit var syncRepo: FakeSyncRepository
    private lateinit var workScheduler: NoOpWorkScheduler
    private lateinit var authViewModel: AuthViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        sessionStore = InMemorySessionStore()
        engramRepo = InMemoryEngramRepository(seedImmediately = true)
        authRepo = FakeAuthRepository(sessionStore)
        syncRepo = FakeSyncRepository(engramRepo, authRepo)
        workScheduler = NoOpWorkScheduler()
        authViewModel = AuthViewModel(authRepo, syncRepo, workScheduler)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun guestMode_startsUnauthenticated_andBlocksCloudSync() {
        val state = authViewModel.uiState.value
        assertEquals(UserRole.GUEST, state.role)
        assertFalse(state.isAuthenticated)
        assertNull(state.user)

        authViewModel.syncLocalToCloud()
        assertNotNull(authViewModel.uiState.value.syncError)
        assertTrue(authViewModel.uiState.value.syncError!!.contains("Sign in"))
    }

    @Test
    fun signUp_validatesInputsBeforeCallingBackend() {
        authViewModel.signUp(
            email = "invalid-email",
            password = "short",
            confirmPassword = "mismatch",
            displayName = "A",
            bio = "",
            preferredLanguage = "EN"
        )
        assertEquals("Enter a valid email address", authViewModel.uiState.value.authError)
        assertFalse(authViewModel.uiState.value.isAuthenticated)

        authViewModel.signUp(
            email = "student@palace.edu",
            password = "Password123",
            confirmPassword = "DifferentPassword",
            displayName = "Amina",
            bio = "",
            preferredLanguage = "KZ"
        )
        assertEquals("Passwords do not match", authViewModel.uiState.value.authError)
        assertFalse(authViewModel.uiState.value.isAuthenticated)
    }

    @Test
    fun signUp_authenticatesPersistsSessionAcrossRestart_andSchedulesPeriodicSync() {
        authViewModel.signUp(
            email = "mnemonist@palace.edu",
            password = "SecurePassword1",
            confirmPassword = "SecurePassword1",
            displayName = "Alisher",
            bio = "Spatial loci enthusiast",
            preferredLanguage = "KZ"
        )

        val authedState = authViewModel.uiState.value
        assertTrue(authedState.isAuthenticated)
        assertEquals(UserRole.AUTHENTICATED, authedState.role)
        assertEquals("Alisher", authedState.user?.displayName)
        assertEquals("KZ", authedState.user?.preferredLanguage)
        assertEquals(true, workScheduler.periodicSyncEnabled)

        // Simulate app restart with a fresh ViewModel reading the same persisted SessionStore
        val restartedViewModel = AuthViewModel(authRepo, syncRepo, workScheduler)
        assertTrue(restartedViewModel.uiState.value.isAuthenticated)
        assertEquals("mnemonist@palace.edu", restartedViewModel.uiState.value.user?.email)
        assertEquals("Alisher", restartedViewModel.uiState.value.user?.displayName)
    }

    @Test
    fun remoteProfile_updateAnd401SessionExpiry_handledGracefully() {
        authViewModel.signUp(
            email = "writer@palace.edu",
            password = "SecurePassword1",
            confirmPassword = "SecurePassword1",
            displayName = "Writer One",
            bio = "Initial bio",
            preferredLanguage = "EN"
        )

        authViewModel.updateRemoteProfile(
            displayName = "Chief Archivist",
            bio = "Updated literary focus",
            preferredLanguage = "RU"
        )
        assertEquals("Chief Archivist", authViewModel.uiState.value.user?.displayName)
        assertEquals("RU", authViewModel.uiState.value.user?.preferredLanguage)

        // Simulate server returning 401 (revoked/expired JWT)
        authRepo.simulateUnauthorizedOnProfile = true
        authViewModel.refreshRemoteProfile(force = true)

        assertFalse(authViewModel.uiState.value.isAuthenticated)
        assertEquals(UserRole.GUEST, authViewModel.uiState.value.role)
        assertNotNull(authViewModel.uiState.value.profileError)
    }

    @Test
    fun cloudSync_uploadsLocalChanges_andRestoresSnapshotAtomically() = runTest(testDispatcher) {
        authViewModel.signUp(
            email = "sync@palace.edu",
            password = "SecurePassword1",
            confirmPassword = "SecurePassword1",
            displayName = "Sync Tester",
            bio = "",
            preferredLanguage = "EN"
        )

        val palaceVm = PresqueVuViewModel(
            repository = engramRepo,
            quotesRepository = FakeQuotesRepository(),
            syncRepository = syncRepo
        )

        // Create a local constant offline -> marks pending change
        palaceVm.addConstant(
            title = "Library Locker PIN",
            secretValue = "9041",
            category = ConstantCategory.ADDRESS,
            hint = "Third floor east wing"
        )
        assertTrue(authViewModel.uiState.value.syncStatus.pendingChangesCount >= 1)

        // Sync up to cloud -> clears pending changes
        authViewModel.syncLocalToCloud()
        assertEquals(0, authViewModel.uiState.value.syncStatus.pendingChangesCount)
        assertNotNull(authViewModel.uiState.value.syncStatus.lastSyncedAt)

        // Delete the constant locally, then restore from cloud -> item comes back!
        val addedId = palaceVm.uiState.value.constants.first { it.title == "Library Locker PIN" }.id
        palaceVm.deleteConstant(addedId)
        assertFalse(palaceVm.uiState.value.constants.any { it.id == addedId })

        authViewModel.restoreFromCloud()
        assertTrue(palaceVm.uiState.value.constants.any { it.id == addedId })
    }

    @Test
    fun logout_clearsSessionAndCancelsPeriodicCloudSync() {
        authViewModel.signUp(
            email = "logout@palace.edu",
            password = "SecurePassword1",
            confirmPassword = "SecurePassword1",
            displayName = "Logout User",
            bio = "",
            preferredLanguage = "EN"
        )
        assertTrue(authViewModel.uiState.value.isAuthenticated)

        authViewModel.logout()
        assertFalse(authViewModel.uiState.value.isAuthenticated)
        assertEquals(UserRole.GUEST, authViewModel.uiState.value.role)
        assertEquals(false, workScheduler.periodicSyncEnabled)
    }

    @Test
    fun discoverQuotes_servesOfflineCachedQuotesWhenNetworkIsDown() = runTest(testDispatcher) {
        val cachedBundle = CachedQuotesBundle(
            quotes = listOf(
                RemoteQuote(1, "Memory is the treasury and guardian of all things.", "Cicero"),
                RemoteQuote(2, "We are our memory.", "Jorge Luis Borges")
            ),
            lastCachedAt = System.currentTimeMillis() - 600_000L, // stale (> 5 min) so refresh runs
            isRandomBatch = false,
            totalAvailable = 100
        )
        val offlineQuotesRepo = FakeQuotesRepository(
            shouldFail = true,
            failureMessage = "No internet connection",
            initialCached = cachedBundle
        )
        val palaceVm = PresqueVuViewModel(
            repository = engramRepo,
            quotesRepository = offlineQuotesRepo
        )

        palaceVm.ensureDiscoverQuotesLoaded()

        val state = palaceVm.uiState.value.discoverQuotesState
        assertTrue("Offline fallback must preserve cached quotes in Success state", state is DiscoverQuotesUiState.Success)
        val success = state as DiscoverQuotesUiState.Success
        assertTrue(success.isFromCache)
        assertEquals(2, success.quotes.size)
        assertNotNull(success.refreshError)
    }
}

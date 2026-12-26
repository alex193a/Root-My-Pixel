package com.alex193a.rootmypixel.data.repository

import android.content.ContextWrapper
import com.alex193a.rootmypixel.core.Result
import com.alex193a.rootmypixel.data.datasource.PayloadLocalDataSource
import com.alex193a.rootmypixel.data.model.BundledProfileDto
import com.alex193a.rootmypixel.data.model.toDomain
import com.alex193a.rootmypixel.domain.model.DeviceSnapshot
import com.alex193a.rootmypixel.domain.model.PayloadKind
import com.alex193a.rootmypixel.domain.repository.PayloadError
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class PayloadRepositoryImplTest {

    private lateinit var repository: PayloadRepositoryImpl

    private val testProfiles = listOf(
        BundledProfileDto(
            profileId = "mustang-CP2A.260705.006",
            codename = "mustang",
            kernelRelease = "6.6.118-android15-9",
            buildDisplay = "CP2A.260705.006",
            exploitAsset = "exploits/mustang-CP2A.260705.006.so",
            kmi = "android15-6.6",
        ),
        BundledProfileDto(
            profileId = "frankel-CP2A.260605.012",
            codename = "frankel",
            kernelRelease = "6.6.89",
            buildDisplay = "CP2A.260605.012",
            exploitAsset = "exploits/frankel-CP2A.260605.012.so",
            kmi = "android15-6.6",
        )
    )

    private class FakeLocalDataSource(private val profiles: List<BundledProfileDto>) :
        PayloadLocalDataSource(ContextWrapper(null)) {

        override fun loadProfiles(): kotlin.Result<List<BundledProfileDto>> {
            return kotlin.Result.success(profiles)
        }
    }

    @Before
    fun setUp() {
        val fakeDataSource = FakeLocalDataSource(testProfiles)
        val tempDir = File(System.getProperty("java.io.tmpdir"), "rootmypixel_test")
        repository = PayloadRepositoryImpl(fakeDataSource, tempDir)
    }

    @Test
    fun resolveTarget_exactMatch_returnsProfile() = runBlocking {
        val snapshot = DeviceSnapshot(
            kernelRelease = "6.6.118-android15-9",
            kernelVersion = "Linux version 6.6.118-android15-9-g690101101069",
            buildDisplay = "CP2A.260705.006",
            sdkVersion = 36,
            abi = "arm64-v8a",
            pageSize = 4096,
            model = "Pixel 10 Pro XL",
            device = "mustang",
        )

        val result = repository.resolveTarget(snapshot)
        assertTrue(result is Result.Success)
        assertEquals("mustang-CP2A.260705.006", (result as Result.Success).data.profileId)
    }

    @Test
    fun resolveTarget_kernelVersionPrefixMatch_returnsProfile() = runBlocking {
        val snapshot = DeviceSnapshot(
            kernelRelease = "6.6.89",
            kernelVersion = "Linux version 6.6.89-android15-7-g96da6eff8481-ab12814056-extra",
            buildDisplay = "CP2A.260605.012",
            sdkVersion = 36,
            abi = "arm64-v8a",
            pageSize = 4096,
            model = "Pixel 10",
            device = "frankel",
        )

        val result = repository.resolveTarget(snapshot)
        assertTrue(result is Result.Success)
        assertEquals("frankel-CP2A.260605.012", (result as Result.Success).data.profileId)
    }

    @Test
    fun resolveTarget_byProfileId_returnsProfile() = runBlocking {
        val result = repository.resolveTarget("mustang-CP2A.260705.006")
        assertTrue(result is Result.Success)
        assertEquals("mustang", (result as Result.Success).data.codename)
    }

    @Test
    fun resolveTarget_differentBuildDisplay_stillMatchesProfile() = runBlocking {
        val snapshot = DeviceSnapshot(
            kernelRelease = "6.6.118-android15-9",
            kernelVersion = "Linux version 6.6.118-android15-9-g690101101069",
            buildDisplay = "DIFFERENT.BUILD.123",
            sdkVersion = 36,
            abi = "arm64-v8a",
            pageSize = 4096,
            model = "Pixel 10 Pro XL",
            device = "mustang",
        )

        val result = repository.resolveTarget(snapshot)
        assertTrue(result is Result.Success)
        assertEquals("mustang-CP2A.260705.006", (result as Result.Success).data.profileId)
    }

    @Test
    fun resolveTarget_unsupportedDevice_returnsError() = runBlocking {
        val snapshot = DeviceSnapshot(
            kernelRelease = "5.10.0",
            kernelVersion = "Linux version 5.10.0",
            buildDisplay = "UNKNOWN",
            sdkVersion = 30,
            abi = "arm64-v8a",
            pageSize = 4096,
            model = "Unknown Phone",
            device = "unknown",
        )

        val result = repository.resolveTarget(snapshot)
        assertTrue(result is Result.Error)
        assertTrue((result as Result.Error).error is PayloadError.UnsupportedError)
    }

    private fun repositoryWith(profiles: List<BundledProfileDto>): PayloadRepositoryImpl {
        val tempDir = File(System.getProperty("java.io.tmpdir"), "rootmypixel_test_shared")
        return PayloadRepositoryImpl(FakeLocalDataSource(profiles), tempDir)
    }

    private fun mustangProfile(
        build: String,
        kernelRelease: String,
        asset: String = "exploits/mustang-$build.so",
    ) = BundledProfileDto(
        profileId = "mustang-$build",
        codename = "mustang",
        kernelRelease = kernelRelease,
        buildDisplay = build,
        exploitAsset = asset,
        kmi = "android15-6.6",
    )


    @Test
    fun resolveTarget_selectsStandaloneCveWhenOnly98260ProfileExists() = runBlocking {
        val standalone = BundledProfileDto(
            profileId = "kodiak-CP4A.261205.008.A2",
            codename = "kodiak",
            kernelRelease = "6.12.81-android16-6-gda51e9e59a3c-ab16583845-4k",
            buildDisplay = "CP4A.261205.008.A2/B2",
            exploitAsset = "exploits98260/libtimer_pixel11.so",
            kmi = "android16-6.12",
            cve = "CVE-2026-98260",
            payloadKind = PayloadKind.STANDALONE,
        )
        val repo = repositoryWith(listOf(standalone))
        val snapshot = DeviceSnapshot(
            kernelRelease = "6.12.81-android16-6-gda51e9e59a3c-ab16583845-4k",
            kernelVersion = "Linux version 6.12.81-android16-6-gda51e9e59a3c-ab16583845-4k",
            buildDisplay = "CP4A.261205.008.B2",
            sdkVersion = 36,
            abi = "arm64-v8a",
            pageSize = 4096,
            model = "Pixel 11 Pro XL",
            device = "kodiak",
        )

        val result = repo.resolveTarget(snapshot)
        assertTrue(result is Result.Success)
        val profile = (result as Result.Success).data
        assertEquals("CVE-2026-98260", profile.cve)
        assertEquals(PayloadKind.STANDALONE, profile.payloadKind)
    }

    @Test
    fun bundledProfileDto_defaultsToAppPayload43499() {
        val dto = mustangProfile("CP2A.260705.006", "6.6.118-android15-8")
        val profile = dto.toDomain()
        assertEquals("CVE-2026-43499", profile.cve)
        assertEquals(PayloadKind.APP_PAYLOAD, profile.payloadKind)
    }

    @Test
    fun resolveCandidates_returnsAllCvesForSameBuildAndKernel() = runBlocking {
        val kernel = "6.12.81-android16-6-gda51e9e59a3c-ab16583845-4k"
        val base = BundledProfileDto(
            profileId = "kodiak-CP4A.261205.008.A2",
            codename = "kodiak",
            kernelRelease = kernel,
            buildDisplay = "CP4A.261205.008.A2/B2",
            exploitAsset = "exploits98260/libtimer_pixel11.so",
            kmi = "android16-6.12",
            cve = "CVE-2026-98260",
            payloadKind = PayloadKind.STANDALONE,
        )
        val alt = base.copy(
            profileId = "kodiak-CP4A.261205.008.A2-alt",
            exploitAsset = "exploits/alt.so",
            cve = "CVE-2026-99999",
            payloadKind = PayloadKind.APP_PAYLOAD,
        )
        val repo = repositoryWith(listOf(base, alt))
        val snapshot = DeviceSnapshot(
            kernelRelease = kernel,
            kernelVersion = "Linux version $kernel",
            buildDisplay = "CP4A.261205.008.A2/B2",
            sdkVersion = 36,
            abi = "arm64-v8a",
            pageSize = 4096,
            model = "Pixel 11 Pro XL",
            device = "kodiak",
        )

        val result = repo.resolveCandidates(snapshot)
        assertTrue(result is Result.Success)
        val candidates = (result as Result.Success).data
        assertEquals(listOf("CVE-2026-98260", "CVE-2026-99999"), candidates.map { it.cve })
    }

    @Test
    fun resolveTarget_prefersMatchingBuildDisplayAmongSharedKernel() = runBlocking {
        val shared = "6.6.118-android15-8-g53e6e091166e-ab15266607-4k"
        val repo = repositoryWith(
            listOf(
                mustangProfile("CP2A.260605.012", shared),
                mustangProfile("CP2A.260705.006", shared),
            )
        )
        val snapshot = DeviceSnapshot(
            kernelRelease = shared,
            kernelVersion = "Linux version $shared",
            buildDisplay = "CP2A.260705.006",
            sdkVersion = 36,
            abi = "arm64-v8a",
            pageSize = 4096,
            model = "Pixel 10 Pro XL",
            device = "mustang",
        )

        val result = repo.resolveTarget(snapshot)
        assertTrue(result is Result.Success)
        assertEquals("mustang-CP2A.260705.006", (result as Result.Success).data.profileId)
    }

    @Test
    fun resolveTarget_prefersMostSpecificKernelRelease() = runBlocking {
        val prefix = "6.6.118-android15-8"
        val full = "6.6.118-android15-8-g1831c2a45d9b-ab15739706-4k"
        val repo = repositoryWith(
            listOf(
                // legacy prefix entry listed first: must not win over the exact one
                mustangProfile("CP2A.260705.006", prefix),
                mustangProfile("CP2A.260805.005", full),
            )
        )
        val snapshot = DeviceSnapshot(
            kernelRelease = full,
            kernelVersion = "Linux version $full",
            buildDisplay = "UNKNOWN.BUILD",
            sdkVersion = 36,
            abi = "arm64-v8a",
            pageSize = 4096,
            model = "Pixel 10 Pro XL",
            device = "mustang",
        )

        val result = repo.resolveTarget(snapshot)
        assertTrue(result is Result.Success)
        assertEquals("mustang-CP2A.260805.005", (result as Result.Success).data.profileId)
    }
}

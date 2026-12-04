package vexlife.home

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import vexlife.platform.VexLifePlatformRealization

class VexLifeProdHomeTest {
    private val plan =
        VexLifeProdHome.plan(
            personRef = "person.local-user",
            familyRef = "vex-family.local-user",
            deviceName = "Victor's Mac",
            platform = "darwin",
            architecture = "arm64",
            ids =
                VexLifeProdHome.InstallationIds(
                    deviceRef = "device.vexlife.00000000-0000-0000-0000-000000000001",
                    companionLineageRef =
                        "companion-lineage.vexlife.00000000-0000-0000-0000-000000000002",
                ),
            createdAt = "2026-11-04T17:30:00-08:00",
        )

    @Test
    fun targetAwarePlanOwnsCurrentDesktopHomeWireCoordinates() {
        val ids =
            VexLifeProdHome.InstallationIds(
                deviceRef = "device.vexlife.00000000-0000-0000-0000-000000000011",
                companionLineageRef =
                    "companion-lineage.vexlife.00000000-0000-0000-0000-000000000012",
            )
        val mac =
            VexLifeProdHome.planForTarget(
                personRef = VexLifeProdHome.DefaultPersonRef,
                familyRef = VexLifeProdHome.DefaultFamilyRef,
                deviceName = "Test Mac",
                target =
                    VexLifePlatformRealization.Target(
                        platform = VexLifePlatformRealization.PlatformFamily.MACOS,
                        architecture = VexLifePlatformRealization.Architecture.ARM64,
                    ),
                ids = ids,
                createdAt = "2026-12-03T20:00:00-08:00",
            )
        val windows =
            VexLifeProdHome.planForTarget(
                personRef = VexLifeProdHome.DefaultPersonRef,
                familyRef = VexLifeProdHome.DefaultFamilyRef,
                deviceName = "Test Windows",
                target =
                    VexLifePlatformRealization.Target(
                        platform = VexLifePlatformRealization.PlatformFamily.WINDOWS,
                        architecture = VexLifePlatformRealization.Architecture.X86_64,
                    ),
                ids =
                    VexLifeProdHome.InstallationIds(
                        deviceRef = "device.vexlife.00000000-0000-0000-0000-000000000021",
                        companionLineageRef =
                            "companion-lineage.vexlife.00000000-0000-0000-0000-000000000022",
                    ),
                createdAt = "2026-12-03T20:00:00-08:00",
            )

        assertEquals("darwin", mac.installation.platform)
        assertEquals("arm64", mac.installation.architecture)
        assertEquals("windows", windows.installation.platform)
        assertEquals("x86_64", windows.installation.architecture)
    }

    @Test
    fun targetAwarePlanRefusesHomeWireCoordinatesThatProductHasNotDefined() {
        val unsupported =
            VexLifePlatformRealization.Target(
                platform = VexLifePlatformRealization.PlatformFamily.ANDROID,
                architecture = VexLifePlatformRealization.Architecture.ARM64,
            )

        assertFailsWith<IllegalStateException> {
            VexLifeProdHome.planForTarget(
                personRef = VexLifeProdHome.DefaultPersonRef,
                familyRef = VexLifeProdHome.DefaultFamilyRef,
                deviceName = "Android test device",
                target = unsupported,
                ids =
                    VexLifeProdHome.InstallationIds(
                        deviceRef = "device.vexlife.00000000-0000-0000-0000-000000000023",
                        companionLineageRef =
                            "companion-lineage.vexlife.00000000-0000-0000-0000-000000000024",
                    ),
                createdAt = "2026-12-03T20:00:00-08:00",
            )
        }
    }

    @Test
    fun newImplementationPreservesCanonicalVexLifeHomeAndLineageIdentity() {
        assertEquals("vexlife.home/v0", plan.manifest.schemaVersion)
        assertEquals("vex-home.${plan.installation.deviceRef}", plan.manifest.homeRef)
        assertTrue(plan.installation.deviceRef.startsWith("device.vexlife."))
        assertTrue(plan.installation.companionLineageRef.startsWith("companion-lineage.vexlife."))

        assertFalse(plan.manifest.homeRef.startsWith("vex-home.prod."))
        assertFalse(plan.installation.deviceRef.startsWith("device.vexlife-prod."))
        assertFalse(
            plan.installation.companionLineageRef.startsWith("companion-lineage.vexlife-prod.")
        )
    }

    @Test
    fun productRuntimeCoordinatesDoNotReplaceCanonicalHomeConfiguration() {
        assertEquals(listOf("config", "devices", "runtime", "recovery"), plan.directories)
        assertEquals("config/model.json", plan.manifest.modelConfigurationRef)
        assertEquals(null, plan.manifest.cultureManifestRef)
        assertEquals(
            "runtime/vexlife-prod/model-binding.json",
            VexLifeProdHome.ModelConfigurationRelativePath,
        )
        assertTrue(plan.writes.contains(VexLifeProdHome.CanonicalModelConfigurationRelativePath))
        assertTrue(plan.writes.contains(VexLifeProdHome.ModelConfigurationRelativePath))
        assertEquals(
            VexLifeProdHome.CanonicalModelConfigurationSchema,
            plan.canonicalModelConfiguration.schemaVersion,
        )
        assertEquals("UNCONFIGURED", plan.canonicalModelConfiguration.state)
    }

    @Test
    fun productRuntimeBindingCannotSilentlyDownloadFallbackOrActivate() {
        val model = plan.initialModelConfiguration

        assertEquals("UNCONFIGURED", model.state)
        assertFalse(model.automaticFallback)
        assertFalse(model.automaticDownload)
        assertFalse(model.automaticActivation)
    }

    @Test
    fun bootstrapPlanPreservesExistingHumanContinuityAndDeletesNothing() {
        val receipt = plan.receipt

        assertFalse(receipt.legacyVexLifeHomeImported)
        assertFalse(receipt.personalMemoryImported)
        assertFalse(receipt.modelArtifactDownloaded)
        assertFalse(receipt.existingDataDeleted)
        assertEquals("PRESERVE_AND_CLASSIFY", plan.manifest.existingHomePolicy)
    }

    @Test
    fun repositoryProductNameCannotMintAnotherVexIdentity() {
        assertFailsWith<IllegalArgumentException> {
            VexLifeProdHome.InstallationIds(
                deviceRef = "device.vexlife-prod.00000000-0000-0000-0000-000000000001",
                companionLineageRef =
                    "companion-lineage.vexlife-prod.00000000-0000-0000-0000-000000000002",
            )
        }
    }

    @Test
    fun homeAndCompanionRefsRemainOneBorrowedBindingScope() {
        val (homeRef, lineageRef) = VexLifeProdHome.bindingScope(plan.manifest)

        assertEquals(plan.manifest.homeRef, homeRef)
        assertEquals(plan.manifest.currentCompanionLineageRef, lineageRef)
    }
}

// [VXG RealForever]

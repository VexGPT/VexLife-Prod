package vexlife.service

import java.nio.file.Path
import vexlife.localasr.VexLifeLocalAsrComposerOutputStore
import vexlife.localasr.VexLifeLocalAsrModels
import vexlife.localasr.VexLifeLocalAsrProvider
import vexlife.localasr.VexLifeLocalAsrRuntime
import vexlife.localasr.VexLifeLocalAsrSelection
import vexlife.localasr.VexLifeLocalAsrSelectionStore
import vexlife.localasr.VexLifeLocalAsrSpokenLanguageStore

/**
 * Service-lifetime composition for the existing Local ASR relationships.
 *
 * This host owns no speech-recognition semantic State. Selection, spoken-language and Composer-output
 * meaning remain in their existing source/store owners; model artifact law remains in
 * [VexLifeLocalAsrModels]; provider/runtime currentness remains in the existing provider/runtime.
 *
 * The host only keeps those concrete realizations on one Product Home/process lifetime so the
 * transport adapter can reach them without returning Local ASR implementation detail to the
 * top-level Product service.
 */
internal class VexLifeLocalAsrServiceHost(
    private val productHome: Path,
) {
    val selectionStore =
        VexLifeLocalAsrSelectionStore(
            productHome,
        )

    val spokenLanguageStore =
        VexLifeLocalAsrSpokenLanguageStore(
            productHome,
        )

    val composerOutputStore =
        VexLifeLocalAsrComposerOutputStore(
            productHome,
        )

    val models =
        VexLifeLocalAsrModels(
            productHome = productHome,
            selectionStore = selectionStore,
        )

    private val runtime =
        VexLifeLocalAsrRuntime()

    fun provider(
        selection: VexLifeLocalAsrSelection.Value,
    ): VexLifeLocalAsrProvider =
        VexLifeLocalAsrProvider.fromHome(
            productHome = productHome,
            selection = selection,
            runtime = runtime,
        )

    fun closeModels() {
        models.close()
    }

    fun closeRuntime() {
        runtime.close()
    }
}

// [VXG RealForever]

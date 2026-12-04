package vexlife.service

import java.nio.file.Path
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val observationCounter =
        AtomicLong(
            0,
        )

    private val mutableObservationRevision =
        MutableStateFlow(
            0L,
        )

    val observationRevision: StateFlow<Long> =
        mutableObservationRevision.asStateFlow()

    fun publishObservation() {
        mutableObservationRevision.value =
            observationCounter.incrementAndGet()
    }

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
            onChanged = ::publishObservation,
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

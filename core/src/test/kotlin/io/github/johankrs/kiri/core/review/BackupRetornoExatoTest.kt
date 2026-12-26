package io.github.johankrs.kiri.core.review

import io.github.johankrs.kiri.core.backup.*
import io.github.johankrs.kiri.core.tv.*
import io.github.johankrs.kiri.core.layout.*
import kotlin.test.*

/** Desfazer é um retorno completo ao mesmo aparelho. Migrar preserva perfis alheios. */
class BackupRetornoExatoTest {
    private val externo = mapOf(
        TvHomeItems.KEY to StoredValue.Text("app:teste/A"),
        "home.phone.portrait.layout" to StoredValue.Text(HomeLayoutCodec.encode(HomeLayout())),
    )
    private val partes = BackupPart.entries.toSet() - BackupPart.WALLPAPER

    @Test fun voltaParaAparelhoSemPerfis() {
        val antes = emptyMap<String,StoredValue>()
        val durante = BackupPlan.restore(antes, externo, setOf(BackupPart.HOME))
        assertEquals(antes, BackupPlan.restore(durante, antes, partes, sameDeviceUndo = true))
    }
    @Test fun voltaParaUmUnicoPerfil() {
        val antes = mapOf(TvHomeItems.KEY to StoredValue.Text("app:teste/B"))
        val durante = BackupPlan.restore(antes, externo, setOf(BackupPart.HOME))
        assertEquals(antes, BackupPlan.restore(durante, antes, partes, sameDeviceUndo = true))
    }
    @Test fun migracaoContinuaPreservandoOutrosPerfis() {
        val celular = externo.filterKeys { it.startsWith("home.") }
        val tv = externo - celular.keys
        assertEquals(externo, BackupPlan.restore(celular, tv, partes))
        assertEquals(externo, BackupPlan.restore(tv, celular, partes))
    }
}

package io.github.johankrs.kiri.review
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.app.Activity
import java.io.File

/** Renderiza a árvore original no canvas nativo do Android em um teste Robolectric. */
fun Activity.salvarQuadro(pasta: File, nome: String) {
    val alvo = findViewById<View>(android.R.id.content)
    val imagem = Bitmap.createBitmap(alvo.width, alvo.height, Bitmap.Config.ARGB_8888)
    alvo.draw(Canvas(imagem))
    File(pasta, "$nome.png").outputStream().use { imagem.compress(Bitmap.CompressFormat.PNG,100,it) }
    imagem.recycle()
}

package br.com.plateview.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

object Fotos {
    /** Cria um arquivo temporário para a câmera salvar a foto. */
    fun novoArquivo(ctx: Context): Uri {
        val pasta = File(ctx.cacheDir, "fotos").apply { mkdirs() }
        val arquivo = File(pasta, "refeicao.jpg")
        return FileProvider.getUriForFile(ctx, "${ctx.packageName}.fotos", arquivo)
    }

    /**
     * Lê a foto, corrige a rotação e reduz para no máximo [lado] px no maior lado.
     * Foto menor = envio mais rápido e custo de IA menor, sem perder o que importa.
     */
    fun paraJpegBase64(ctx: Context, uri: Uri, lado: Int = 1024): String {
        val saida = ByteArrayOutputStream()
        carregar(ctx, uri, lado).compress(Bitmap.CompressFormat.JPEG, 85, saida)
        return Base64.encodeToString(saida.toByteArray(), Base64.NO_WRAP)
    }

    /** Bitmap já girado e reduzido, para mostrar na tela ou enviar. */
    fun carregar(ctx: Context, uri: Uri, lado: Int): Bitmap {
        val opcoes = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opcoes) }
        var amostra = 1
        while (maxOf(opcoes.outWidth, opcoes.outHeight) / (amostra * 2) >= lado) amostra *= 2

        val original = ctx.contentResolver.openInputStream(uri)!!.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = amostra })
        } ?: error("Não foi possível abrir a foto.")

        val graus = ctx.contentResolver.openInputStream(uri)!!.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        }
        val escala = minOf(1f, lado.toFloat() / maxOf(original.width, original.height))
        val m = Matrix().apply { postScale(escala, escala); postRotate(graus) }
        return Bitmap.createBitmap(original, 0, 0, original.width, original.height, m, true)
    }
}

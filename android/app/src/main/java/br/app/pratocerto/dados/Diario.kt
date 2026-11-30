package br.app.pratocerto.dados

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Um alimento registrado no diário. Os nutrientes são gravados já calculados,
 * para o histórico não mudar se a tabela for atualizada.
 */
@Entity(tableName = "itens_diario")
data class ItemDiario(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val data: String, // AAAA-MM-DD
    val refeicao: String,
    val tacoId: Int?,
    val nome: String,
    val gramas: Double,
    val kcal: Double,
    val proteinaG: Double,
    val carboidratoG: Double,
    val gorduraG: Double,
    val fibraG: Double,
    val criadoEm: Long = System.currentTimeMillis(),
) {
    val nutrientes get() = Nutrientes(kcal, proteinaG, carboidratoG, gorduraG, fibraG)
}

@Dao
interface DiarioDao {
    @Query("SELECT * FROM itens_diario WHERE data = :data ORDER BY criadoEm")
    fun doDia(data: String): Flow<List<ItemDiario>>

    @Insert
    suspend fun inserir(itens: List<ItemDiario>)

    @Delete
    suspend fun apagar(item: ItemDiario)
}

@Database(entities = [ItemDiario::class], version = 1, exportSchema = false)
abstract class BancoApp : RoomDatabase() {
    abstract fun diario(): DiarioDao

    companion object {
        @Volatile private var instancia: BancoApp? = null

        fun obter(ctx: Context): BancoApp = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(ctx.applicationContext, BancoApp::class.java, "pratocerto.db")
                .build().also { instancia = it }
        }
    }
}

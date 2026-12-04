package br.com.plateview.app.dados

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
@kotlinx.serialization.Serializable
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
    /** Bebida: a quantidade está em ml, não em g. */
    @androidx.room.ColumnInfo(defaultValue = "0") val liquido: Boolean = false,
) {
    val unidade: String get() = if (liquido) "ml" else "g"
    val nutrientes get() = Nutrientes(kcal, proteinaG, carboidratoG, gorduraG, fibraG)
}

/** Um alimento que a pessoa usa muito, com a porção que ela costuma colocar. */
data class AlimentoFrequente(
    val tacoId: Int,
    val nome: String,
    val vezes: Int,
    val gramas: Double,
)

/** Quantas vezes a pessoa registrou cada alimento (para sugerir primeiro o que ela mais usa). */
data class UsoAlimento(val tacoId: Int, val vezes: Int)

/** Um alimento dentro de um combo. */
@kotlinx.serialization.Serializable
data class ItemCombo(val tacoId: Int, val nome: String, val gramas: Double)

/** Combinação salva pela pessoa (ex.: whey + banana + creatina), para colocar de uma vez numa refeição. */
@kotlinx.serialization.Serializable
@Entity(tableName = "combos")
data class Combo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nome: String,
    /** Lista de [ItemCombo] em JSON. */
    val itensJson: String,
) {
    val itens: List<ItemCombo>
        get() = runCatching { kotlinx.serialization.json.Json.decodeFromString<List<ItemCombo>>(itensJson) }.getOrDefault(emptyList())

    companion object {
        fun de(nome: String, itens: List<ItemCombo>) =
            Combo(nome = nome, itensJson = kotlinx.serialization.json.Json.encodeToString(itens))
    }
}

/** Água bebida (um registro por vez que a pessoa toca no botão). */
@kotlinx.serialization.Serializable
@Entity(tableName = "agua")
data class AguaRegistro(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val data: String, // AAAA-MM-DD
    val ml: Int,
    val criadoEm: Long = System.currentTimeMillis(),
)

data class AguaDia(val data: String, val ml: Int)

/** Totais de um dia, para o histórico. */
data class ResumoDia(
    val data: String,
    val kcal: Double,
    val proteinaG: Double,
    val carboidratoG: Double,
    val gorduraG: Double,
    val fibraG: Double,
    val itens: Int,
    val refeicoes: Int,
) {
    val nutrientes get() = Nutrientes(kcal, proteinaG, carboidratoG, gorduraG, fibraG)
    val dia: java.time.LocalDate get() = java.time.LocalDate.parse(data)
}

@Dao
interface DiarioDao {
    @Query(
        """SELECT data, SUM(kcal) AS kcal, SUM(proteinaG) AS proteinaG, SUM(carboidratoG) AS carboidratoG,
           SUM(gorduraG) AS gorduraG, SUM(fibraG) AS fibraG, COUNT(*) AS itens, COUNT(DISTINCT refeicao) AS refeicoes
           FROM itens_diario GROUP BY data ORDER BY data DESC LIMIT 365""",
    )
    fun resumoDosDias(): Flow<List<ResumoDia>>

    @Query("DELETE FROM itens_diario")
    suspend fun apagarTudo()

    /** Os mais usados, com a porção média arredondada para 5 g ("a quantidade que a pessoa costuma colocar"). */
    @Query(
        """SELECT tacoId, nome, COUNT(*) AS vezes, ROUND(AVG(gramas) / 5.0) * 5.0 AS gramas
           FROM itens_diario WHERE tacoId IS NOT NULL
           GROUP BY tacoId ORDER BY vezes DESC, MAX(criadoEm) DESC LIMIT 12""",
    )
    fun maisUsados(): Flow<List<AlimentoFrequente>>

    /** Base do jogo: o que foi registrado, por dia e refeição. */
    @Query("SELECT data, refeicao, SUM(kcal) AS kcal, SUM(fibraG) AS fibraG FROM itens_diario GROUP BY data, refeicao")
    fun linhasPorRefeicao(): Flow<List<LinhaRefeicao>>

    @Query("SELECT * FROM combos ORDER BY id DESC")
    fun combos(): Flow<List<Combo>>

    @Insert
    suspend fun inserirCombo(combo: Combo)

    @Delete
    suspend fun apagarCombo(combo: Combo)

    @androidx.room.Update
    suspend fun atualizarCombo(combo: Combo)

    @Query("SELECT * FROM itens_diario ORDER BY data, criadoEm")
    suspend fun todosItens(): List<ItemDiario>

    @Query("SELECT * FROM combos ORDER BY id")
    suspend fun todosCombos(): List<Combo>

    @Query("SELECT COALESCE(SUM(ml), 0) FROM agua WHERE data = :data")
    fun aguaDoDia(data: String): Flow<Int>

    @Query("SELECT data, SUM(ml) AS ml FROM agua GROUP BY data")
    fun aguaPorDia(): Flow<List<AguaDia>>

    @Insert
    suspend fun inserirAgua(registro: AguaRegistro)

    @Insert
    suspend fun inserirAguas(registros: List<AguaRegistro>)

    @Query("DELETE FROM agua WHERE id = (SELECT id FROM agua WHERE data = :data ORDER BY id DESC LIMIT 1)")
    suspend fun desfazerUltimaAgua(data: String)

    @Query("SELECT * FROM agua ORDER BY id")
    suspend fun todasAguas(): List<AguaRegistro>

    @Query("DELETE FROM agua")
    suspend fun apagarAguas()

    @Query("DELETE FROM combos")
    suspend fun apagarCombos()

    @Query("SELECT tacoId, COUNT(*) AS vezes FROM itens_diario WHERE tacoId IS NOT NULL GROUP BY tacoId")
    fun usoPorAlimento(): Flow<List<UsoAlimento>>

    /** O que a pessoa costuma comer nesta refeição (ex.: no café da manhã), para sugerir primeiro. */
    @Query("SELECT tacoId, COUNT(*) AS vezes FROM itens_diario WHERE tacoId IS NOT NULL AND refeicao = :refeicao GROUP BY tacoId")
    fun usoNaRefeicao(refeicao: String): Flow<List<UsoAlimento>>

    /** Os alimentos mais repetidos nesta refeição, com a porção média: o "café da manhã de sempre". */
    @Query(
        """SELECT tacoId, nome, COUNT(*) AS vezes, ROUND(AVG(gramas) / 5.0) * 5.0 AS gramas
           FROM itens_diario WHERE tacoId IS NOT NULL AND refeicao = :refeicao
           GROUP BY tacoId HAVING COUNT(*) >= 2 ORDER BY vezes DESC, MAX(criadoEm) DESC LIMIT 6""",
    )
    fun habitosDaRefeicao(refeicao: String): Flow<List<AlimentoFrequente>>

    @Query("SELECT * FROM alimentos_proprios ORDER BY id")
    fun proprios(): Flow<List<AlimentoProprio>>

    @Query("SELECT * FROM alimentos_proprios ORDER BY id")
    suspend fun todosProprios(): List<AlimentoProprio>

    @Query("SELECT * FROM alimentos_proprios WHERE codigo = :codigo LIMIT 1")
    suspend fun proprioPorCodigo(codigo: String): AlimentoProprio?

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun inserirProprio(p: AlimentoProprio): Long

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun inserirProprios(lista: List<AlimentoProprio>)

    @Query("DELETE FROM alimentos_proprios")
    suspend fun apagarProprios()

    @Query("SELECT COUNT(*) FROM itens_diario")
    suspend fun contar(): Int

    @Query("SELECT * FROM pesagens ORDER BY data DESC, id DESC")
    fun pesagens(): Flow<List<Pesagem>>

    @Query("SELECT * FROM pesagens ORDER BY data, id")
    suspend fun todasPesagens(): List<Pesagem>

    @Query("SELECT * FROM pesagens ORDER BY data DESC, id DESC LIMIT 1")
    suspend fun ultimaPesagem(): Pesagem?

    @Query("SELECT * FROM pesagens WHERE data = :data ORDER BY id DESC LIMIT 1")
    suspend fun pesagemDoDia(data: String): Pesagem?

    @Query("DELETE FROM pesagens WHERE data = :data")
    suspend fun apagarPesagensDoDia(data: String)

    @Insert
    suspend fun inserirPesagem(p: Pesagem)

    @Insert
    suspend fun inserirPesagens(lista: List<Pesagem>)

    @Query("DELETE FROM pesagens WHERE id = :id")
    suspend fun apagarPesagem(id: Long)

    @Query("DELETE FROM pesagens")
    suspend fun apagarPesagens()

    @Query("SELECT * FROM itens_diario WHERE data = :data ORDER BY criadoEm")
    fun doDia(data: String): Flow<List<ItemDiario>>

    @Insert
    suspend fun inserir(itens: List<ItemDiario>)

    @Delete
    suspend fun apagar(item: ItemDiario)

    @Query("SELECT COUNT(*) FROM itens_diario WHERE data = :data AND refeicao = :refeicao")
    suspend fun contarRefeicao(data: String, refeicao: String): Int

    @Query("DELETE FROM itens_diario WHERE id IN (:ids)")
    suspend fun apagarIds(ids: List<Long>)
}

/** Versão 2: tabela de combos. O diário de quem já usa o app continua intacto. */
private val MIGRACAO_1_2 = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `combos` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nome` TEXT NOT NULL, `itensJson` TEXT NOT NULL)")
    }
}

/** Versão 3: registro de água. */
private val MIGRACAO_2_3 = object : androidx.room.migration.Migration(2, 3) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `agua` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `data` TEXT NOT NULL, `ml` INTEGER NOT NULL, `criadoEm` INTEGER NOT NULL)")
    }
}

/** Versão 4: alimentos de marca, de rótulo e cadastrados pela pessoa. */
private val MIGRACAO_3_4 = object : androidx.room.migration.Migration(3, 4) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `alimentos_proprios` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `nome` TEXT NOT NULL, " +
                "`categoria` TEXT NOT NULL, `kcal` REAL NOT NULL, `proteinaG` REAL NOT NULL, `carboidratoG` REAL NOT NULL, " +
                "`gorduraG` REAL NOT NULL, `fibraG` REAL NOT NULL, `sodioMg` REAL, `porcaoG` REAL NOT NULL, `origem` TEXT NOT NULL, " +
                "`codigo` TEXT, `criadoEm` INTEGER NOT NULL)",
        )
    }
}

/** Versão 5: líquidos em ml (no diário e nos alimentos próprios). */
private val MIGRACAO_4_5 = object : androidx.room.migration.Migration(4, 5) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `itens_diario` ADD COLUMN `liquido` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `alimentos_proprios` ADD COLUMN `liquido` INTEGER NOT NULL DEFAULT 0")
    }
}

/** Versão 6: histórico de peso e medidas (Meu corpo). */
private val MIGRACAO_5_6 = object : androidx.room.migration.Migration(5, 6) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `pesagens` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `data` TEXT NOT NULL, " +
                "`pesoKg` REAL NOT NULL, `cinturaCm` REAL, `quadrilCm` REAL, `figuras` TEXT)",
        )
    }
}

@Database(entities = [ItemDiario::class, Combo::class, AguaRegistro::class, AlimentoProprio::class, Pesagem::class], version = 6, exportSchema = false)
abstract class BancoApp : RoomDatabase() {
    abstract fun diario(): DiarioDao

    companion object {
        @Volatile private var instancia: BancoApp? = null

        fun obter(ctx: Context): BancoApp = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(ctx.applicationContext, BancoApp::class.java, "pratocerto.db") // nome do arquivo mantido: quem atualiza não perde os dados
                .addMigrations(MIGRACAO_1_2, MIGRACAO_2_3, MIGRACAO_3_4, MIGRACAO_4_5, MIGRACAO_5_6)
                .build().also { instancia = it }
        }
    }
}

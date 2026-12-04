package br.com.plateview.app.dados

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.roundToInt

/**
 * Uma semana de refeições fictícias, só para o APK de teste (para ver todas as telas cheias).
 * Nunca entra na versão da loja.
 */
object Exemplo {
    private data class P(val tacoId: Int, val nome: String, val gramas: Double)

    private val cafes = listOf(
        listOf(P(53, "Pão francês", 50.0), P(261, "Manteiga", 8.0), P(471, "Café", 150.0), P(226, "Mamão papaia", 150.0)),
        listOf(P(7, "Aveia em flocos", 30.0), P(448, "Iogurte natural", 170.0), P(182, "Banana prata", 90.0)),
        listOf(P(488, "Ovo cozido", 100.0), P(53, "Pão francês", 50.0), P(461, "Queijo minas frescal", 30.0), P(471, "Café", 150.0)),
        listOf(P(533, "Cuscuz de milho", 150.0), P(490, "Ovo frito", 50.0), P(215, "Suco de laranja", 250.0)),
    )
    private val almocos = listOf(
        listOf(P(3, "Arroz branco", 150.0), P(561, "Feijão carioca", 120.0), P(410, "Peito de frango grelhado", 120.0), P(78, "Alface", 40.0), P(157, "Tomate", 60.0)),
        listOf(P(1, "Arroz integral", 140.0), P(561, "Feijão carioca", 100.0), P(377, "Patinho grelhado", 110.0), P(100, "Brócolis", 80.0)),
        listOf(P(542, "Macarrão à bolonhesa", 300.0), P(78, "Alface", 40.0), P(157, "Tomate", 50.0)),
        listOf(P(540, "Feijoada", 300.0), P(3, "Arroz branco", 120.0), P(116, "Couve refogada", 60.0), P(131, "Farofa", 30.0), P(214, "Laranja", 130.0)),
        listOf(P(3, "Arroz branco", 130.0), P(561, "Feijão carioca", 100.0), P(317, "Salmão grelhado", 120.0), P(109, "Cenoura cozida", 70.0)),
    )
    private val lanches = listOf(
        listOf(P(222, "Maçã", 130.0), P(589, "Castanha-do-pará", 15.0)),
        listOf(P(140, "Pão de queijo", 80.0), P(471, "Café", 100.0)),
        listOf(P(448, "Iogurte natural", 170.0), P(239, "Morango", 100.0)),
        listOf(P(551, "Tapioca com manteiga", 90.0)),
    )
    private val noturnos = listOf(
        listOf(P(Extras.WHEY, "Whey protein", 30.0), P(182, "Banana prata", 100.0), P(Extras.CREATINA, "Creatina", 5.0)),
        listOf(P(448, "Iogurte natural", 170.0), P(7, "Aveia em flocos", 20.0)),
    )
    private val jantares = listOf(
        listOf(P(88, "Batata-doce cozida", 150.0), P(410, "Peito de frango grelhado", 120.0), P(100, "Brócolis", 80.0)),
        listOf(P(37, "Lasanha", 250.0), P(78, "Alface", 40.0)),
        listOf(P(490, "Omelete (ovo frito)", 100.0), P(463, "Queijo mozarela", 30.0), P(157, "Tomate", 60.0)),
        listOf(P(417, "Hambúrguer grelhado", 120.0), P(53, "Pão francês", 50.0), P(78, "Alface", 20.0), P(157, "Tomate", 30.0)),
        listOf(P(129, "Mandioca cozida", 150.0), P(328, "Carne de panela (acém)", 120.0)),
    )

    /** Combos de exemplo para o APK de teste. */
    fun combos() = listOf(
        Combo.de("Whey + banana + creatina", listOf(
            ItemCombo(Extras.WHEY, "Whey protein", 30.0), ItemCombo(182, "Banana prata", 100.0), ItemCombo(Extras.CREATINA, "Creatina", 5.0),
        )),
        Combo.de("Pré-treino", listOf(
            ItemCombo(53, "Pão francês", 50.0), ItemCombo(Extras.PASTA_AMENDOIM, "Pasta de amendoim", 20.0), ItemCombo(182, "Banana prata", 100.0),
        )),
    )

    /** Água dos últimos 7 dias (alguns dias batem a meta, outros não). */
    fun agua(hoje: LocalDate = LocalDate.now()): List<AguaRegistro> {
        val porDia = listOf(2400, 1800, 2800, 2600, 1500, 2800, 1200)
        return porDia.flatMapIndexed { n, total ->
            val dia = hoje.minusDays((6 - n).toLong())
            val copos = total / 400
            (0 until copos).map { i ->
                AguaRegistro(
                    data = dia.toString(), ml = 400,
                    criadoEm = LocalDateTime.of(dia, java.time.LocalTime.of(8 + i, 0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                )
            } + if (total % 400 > 0) listOf(AguaRegistro(data = dia.toString(), ml = total % 400)) else emptyList()
        }
    }

    fun semana(taco: Taco, hoje: LocalDate = LocalDate.now()): List<ItemDiario> = (6 downTo 0).flatMap { atras ->
        val dia = hoje.minusDays(atras.toLong())
        val n = 6 - atras
        // Porções variadas: alguns dias na meta, um acima, outros abaixo.
        val fator = listOf(1.45, 1.3, 1.6, 1.3, 1.4, 1.55, 1.2)[n]
        val refeicoes = buildList {
            add("Café da manhã" to cafes[n % cafes.size] to 7)
            add("Almoço" to almocos[n % almocos.size] to 12)
            if (n % 3 != 2) add("Lanche" to lanches[n % lanches.size] to 16)
            // Hoje ainda não jantou.
            if (atras > 0) add("Jantar" to jantares[n % jantares.size] to 20)
            if (atras > 0 && n % 2 == 0) add("Lanche da noite" to noturnos[(n / 2) % noturnos.size] to 22)
        }
        refeicoes.flatMap { (refeicaoEItens, hora) ->
            val (refeicao, itens) = refeicaoEItens
            itens.mapIndexedNotNull { i, p ->
                val a = taco.porId(p.tacoId) ?: return@mapIndexedNotNull null
                val gramas = if (p.tacoId >= 1000) p.gramas else (p.gramas * fator / 5).roundToInt() * 5.0
                val nut = a.porcao(gramas)
                val quando = LocalDateTime.of(dia, java.time.LocalTime.of(hora, i))
                ItemDiario(
                    data = dia.toString(), refeicao = refeicao, tacoId = p.tacoId, nome = p.nome, gramas = gramas,
                    kcal = nut.kcal, proteinaG = nut.proteinaG, carboidratoG = nut.carboidratoG, gorduraG = nut.gorduraG, fibraG = nut.fibraG,
                    criadoEm = quando.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(),
                )
            }
        }
    }
}

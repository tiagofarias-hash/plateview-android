package br.com.plateview.app.dados

import java.time.LocalDate

/** Soma de um dia para uma refeição (vem do banco). */
data class LinhaRefeicao(
    val data: String,
    val refeicao: String,
    val kcal: Double,
    val fibraG: Double,
)

enum class Nivel(val rotulo: String, val emoji: String, val pontosMinimos: Int) {
    SEMENTE("Semente", "🌱", 0),
    BROTO("Broto", "🌿", 200),
    FOLHA("Folha", "🍃", 600),
    ARVORE("Árvore", "🌳", 1500),
    FLORESTA("Floresta", "🌲", 3500),
}

data class Conquista(
    val id: String,
    val titulo: String,
    val descricao: String,
    val emoji: String,
    val desbloqueada: Boolean,
    /** Ex.: "4 de 7". Só para as que ainda não foram desbloqueadas. */
    val progresso: String? = null,
    /** Mensagem de motivação mostrada na tela de parabéns. */
    val mensagem: String = "",
)

/** Conteúdo da tela de parabéns. */
data class Celebracao(
    val emoji: String,
    val titulo: String,
    val destaque: String,
    val detalhe: String,
    val mensagem: String,
)

data class DiaDaSemana(val data: LocalDate, val registrou: Boolean, val naMeta: Boolean)

data class Progresso(
    val pontos: Int,
    val nivel: Nivel,
    val proximoNivel: Nivel?,
    /** De 0 a 1: quanto falta para o próximo nível. */
    val fracaoProximoNivel: Float,
    val sequenciaAtual: Int,
    val melhorSequencia: Int,
    val diasRegistrados: Int,
    val semana: List<DiaDaSemana>,
    val conquistas: List<Conquista>,
) {
    val pontosParaProximo: Int get() = proximoNivel?.let { it.pontosMinimos - pontos } ?: 0
    val conquistasDesbloqueadas: Int get() = conquistas.count { it.desbloqueada }
}

/**
 * Regras do jogo (tudo calculado no celular, nada vai para o servidor):
 * - 10 pontos por refeição registrada no dia (até 5 refeições).
 * - +20 no dia completo (café da manhã, almoço e jantar).
 * - +30 se o dia ficou dentro da meta (±10%) com pelo menos 2 refeições.
 * - +10 por dia em que a meta de água foi atingida.
 * - Sequência: dias seguidos com pelo menos 1 refeição. Hoje ainda sem registro não quebra a sequência.
 */
object Jogo {
    const val PONTOS_POR_REFEICAO = 10
    const val BONUS_DIA_COMPLETO = 20
    const val BONUS_NA_META = 30
    const val BONUS_AGUA = 10

    private val PRINCIPAIS = setOf("Café da manhã", "Almoço", "Jantar")

    private data class Dia(val data: LocalDate, val refeicoes: Set<String>, val kcal: Double, val fibraG: Double) {
        val completo get() = refeicoes.containsAll(PRINCIPAIS)
        fun naMeta(meta: Int) = refeicoes.size >= 2 && kcal in meta * 0.9..meta * 1.1
        fun pontos(meta: Int) =
            minOf(refeicoes.size, 5) * PONTOS_POR_REFEICAO +
                (if (completo) BONUS_DIA_COMPLETO else 0) +
                (if (naMeta(meta)) BONUS_NA_META else 0)
    }

    fun calcular(
        linhas: List<LinhaRefeicao>,
        hoje: LocalDate,
        metaKcal: Int,
        combosSalvos: Int,
        aguaPorDia: Map<String, Int> = emptyMap(),
        metaAguaMl: Int = 2000,
    ): Progresso {
        val dias = linhas.groupBy { it.data }.map { (data, ls) ->
            Dia(LocalDate.parse(data), ls.map { it.refeicao }.toSet(), ls.sumOf { it.kcal }, ls.sumOf { it.fibraG })
        }.sortedBy { it.data }
        val datas = dias.map { it.data }.toSet()

        val diasAgua = aguaPorDia.count { it.value >= metaAguaMl }
        val pontos = dias.sumOf { it.pontos(metaKcal) } + diasAgua * BONUS_AGUA
        val nivel = Nivel.entries.last { pontos >= it.pontosMinimos }
        val proximo = Nivel.entries.getOrNull(nivel.ordinal + 1)
        val fracao = proximo?.let { (pontos - nivel.pontosMinimos).toFloat() / (it.pontosMinimos - nivel.pontosMinimos) } ?: 1f

        // Sequência atual: conta para trás a partir de hoje (ou de ontem, se hoje ainda não tem registro).
        var cursor = if (hoje in datas) hoje else hoje.minusDays(1)
        var atual = 0
        while (cursor in datas) {
            atual++
            cursor = cursor.minusDays(1)
        }
        var melhor = 0
        var corrida = 0
        var anterior: LocalDate? = null
        dias.forEach { d ->
            corrida = if (anterior != null && d.data == anterior!!.plusDays(1)) corrida + 1 else 1
            melhor = maxOf(melhor, corrida)
            anterior = d.data
        }

        val semana = (6 downTo 0).map { atras ->
            val dia = hoje.minusDays(atras.toLong())
            val d = dias.firstOrNull { it.data == dia }
            DiaDaSemana(dia, d != null, d?.naMeta(metaKcal) == true)
        }

        val diasNaMeta = dias.count { it.naMeta(metaKcal) }
        val diasCompletos = dias.count { it.completo }
        val diasFibra = dias.count { it.fibraG >= 25.0 }
        val refeicoesTotal = dias.sumOf { it.refeicoes.size }

        fun c(id: String, titulo: String, desc: String, emoji: String, atual: Int, meta: Int) =
            Conquista(id, titulo, desc, emoji, atual >= meta, if (atual >= meta) null else "$atual de $meta", Mensagens.conquista(id))

        val conquistas = listOf(
            c("primeiro", "Primeiro prato", "Registre sua primeira refeição", "🍽️", refeicoesTotal, 1),
            c("seq3", "Pegando o ritmo", "3 dias seguidos registrando", "🔥", melhor, 3),
            c("seq7", "Semana perfeita", "7 dias seguidos registrando", "🏅", melhor, 7),
            c("seq14", "Hábito formado", "14 dias seguidos registrando", "💪", melhor, 14),
            c("seq30", "Mês de constância", "30 dias seguidos registrando", "🏆", melhor, 30),
            c("completo", "Dia completo", "Registre café, almoço e jantar no mesmo dia", "✅", diasCompletos, 1),
            c("meta1", "Na mira", "Fique dentro da meta de calorias em 1 dia", "🎯", diasNaMeta, 1),
            c("meta5", "Pontaria", "Fique dentro da meta em 5 dias", "🎯", diasNaMeta, 5),
            c("fibra", "Fibras em dia", "Chegue a 25 g de fibras em 1 dia", "🥦", diasFibra, 1),
            c("agua1", "Hidratado", "Beba sua meta de água em 1 dia", "💧", diasAgua, 1),
            c("agua7", "Fonte de energia", "Bata a meta de água em 7 dias", "🌊", diasAgua, 7),
            c("combo", "Prático", "Salve seu primeiro combo", "🥤", combosSalvos, 1),
            c("refeicoes50", "50 refeições", "Registre 50 refeições", "🥗", refeicoesTotal, 50),
        )

        return Progresso(
            pontos = pontos, nivel = nivel, proximoNivel = proximo, fracaoProximoNivel = fracao.coerceIn(0f, 1f),
            sequenciaAtual = atual, melhorSequencia = melhor, diasRegistrados = dias.size,
            semana = semana, conquistas = conquistas,
        )
    }
}

/** Mensagens de motivação da tela de parabéns. */
object Mensagens {
    fun conquista(id: String) = when (id) {
        "primeiro" -> "O primeiro passo é o mais difícil, e você já deu. Cada prato registrado te aproxima do seu objetivo."
        "seq3" -> "3 dias seguidos! A constância vale mais do que a perfeição. Continue amanhã."
        "seq7" -> "Uma semana inteira! Seu hábito está ganhando força."
        "seq14" -> "Duas semanas de dedicação. Isso já está virando um novo estilo de vida."
        "seq30" -> "30 dias seguidos! Você transformou um objetivo em rotina. Orgulhe-se disso."
        "completo" -> "Café, almoço e jantar registrados. Quem enxerga o dia todo toma decisões melhores."
        "meta1" -> "Na mira! Você ficou dentro da sua meta de calorias hoje."
        "meta5" -> "Cinco dias dentro da meta. Sua pontaria está afiada!"
        "fibra" -> "Fibras em dia ajudam a digestão e a saciedade. Seu corpo agradece."
        "agua1" -> "Hidratação em dia! Água é energia para o treino e para o dia."
        "agua7" -> "7 dias batendo a meta de água. Isso é energia pura!"
        "combo" -> "Registrar fica ainda mais rápido com combos. Menos esforço, mais constância."
        "refeicoes50" -> "50 refeições registradas! Você sabe exatamente o que come, e isso é poder."
        else -> "Cada pequena vitória conta. Continue assim!"
    }

    fun nivel(n: Nivel) = when (n) {
        Nivel.SEMENTE -> "Todo começo é uma semente. Vamos crescer juntos!"
        Nivel.BROTO -> "Você brotou! Os primeiros hábitos já estão criando raízes."
        Nivel.FOLHA -> "Seu hábito está crescendo, folha a folha. Que orgulho!"
        Nivel.ARVORE -> "Uma árvore forte: sua constância já está dando frutos."
        Nivel.FLORESTA -> "Floresta! Você chegou ao topo. Agora é manter e inspirar quem está começando."
    }
}

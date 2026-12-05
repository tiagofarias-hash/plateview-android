package br.com.plateview.app.dados

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Normalizer

@Serializable
data class Alimento(
    val id: Int,
    val nome: String,
    val categoria: String,
    val kcal: Double? = null,
    val proteina_g: Double? = null,
    val carboidrato_g: Double? = null,
    val gordura_g: Double? = null,
    val fibra_g: Double? = null,
    val sodio_mg: Double? = null,
    /** Bebida/líquido: a porção é em ml (os valores por 100 g valem por 100 ml). */
    val liquido: Boolean = false,
    /** Porção que entra preenchida (peso ou volume do item no cardápio da rede). Vazio para os demais alimentos. */
    val porcaoPadraoG: Double? = null,
    /** Rede de fast-food ou lanchonete de onde vêm os valores (McDonald's, Bob's…). */
    val rede: String? = null,
) {
    val unidade: String get() = if (liquido) "ml" else "g"

    /** Como a pessoa lê: sem as vírgulas da tabela ("Queijo, mozarela" vira "Queijo mussarela"). */
    val nomeExibido: String
        get() = NOMES_BRASILEIROS[nome] ?: nome.replace(Regex(",\\s*"), " ").replace(Regex(" +"), " ").trim()
}

/**
 * Põe primeiro o que a pessoa já usa: antes o que ela come nesta refeição, depois o que ela usa em geral.
 * A ordem original (relevância da busca) vale como desempate.
 */
fun ordenarPorUso(resultados: List<Alimento>, naRefeicao: Map<Int, Int>, geral: Map<Int, Int>): List<Alimento> =
    resultados.sortedWith(
        compareByDescending<Alimento> { naRefeicao[it.id] ?: 0 }.thenByDescending { geral[it.id] ?: 0 },
    )

/** Bebidas e líquidos medidos em ml. Vale pela categoria da TACO e por palavras no nome. */
fun ehLiquido(nome: String, categoria: String): Boolean {
    val n = Taco.normalizar(nome)
    if (categoria.startsWith("Bebidas")) return true
    if (Regex("(^| )(po|condensado|creme|ninho em po)( |$)").containsMatchIn(n)) return false
    return Regex("^(leite|suco|agua|cafe|cha|refrigerante|cerveja|vinho|bebida|achocolatado liquido|caldo de cana|vitamina|cappuccino|pingado|chimarrao|energetico|isotonico|kefir)( |$)").containsMatchIn(n) ||
        n.contains(" uht") || n.contains(" suco") || n.contains("bebida vegetal") || n.contains("agua de coco")
}

private val NOMES_BRASILEIROS = mapOf(
    "Queijo, mozarela" to "Queijo mussarela",
    "Pão, trigo, francês" to "Pão francês",
    "Pão, trigo, forma, integral" to "Pão de forma integral",
    "Arroz, tipo 1, cozido" to "Arroz branco cozido",
    "Café, infusão 10%" to "Café coado (sem açúcar)",
    "Arroz, tipo 1, cru" to "Arroz branco cru",
    "Arroz, tipo 2, cozido" to "Arroz branco tipo 2 cozido",
    "Arroz, tipo 2, cru" to "Arroz branco tipo 2 cru",
)

@Serializable
private data class ArquivoTaco(val alimentos: List<Alimento>)

/** Nutrientes de uma porção. Valores ausentes na TACO contam como 0. */
data class Nutrientes(
    val kcal: Double = 0.0,
    val proteinaG: Double = 0.0,
    val carboidratoG: Double = 0.0,
    val gorduraG: Double = 0.0,
    val fibraG: Double = 0.0,
) {
    operator fun plus(o: Nutrientes) = Nutrientes(
        kcal + o.kcal, proteinaG + o.proteinaG, carboidratoG + o.carboidratoG,
        gorduraG + o.gorduraG, fibraG + o.fibraG,
    )

    operator fun times(f: Double) = Nutrientes(kcal * f, proteinaG * f, carboidratoG * f, gorduraG * f, fibraG * f)
}

fun Alimento.porcao(gramas: Double): Nutrientes {
    val f = gramas / 100.0
    return Nutrientes(
        kcal = (kcal ?: 0.0) * f,
        proteinaG = (proteina_g ?: 0.0) * f,
        carboidratoG = (carboidrato_g ?: 0.0) * f,
        gorduraG = (gordura_g ?: 0.0) * f,
        fibraG = (fibra_g ?: 0.0) * f,
    )
}

class Taco(val alimentos: List<Alimento>) {
    private val porId = alimentos.associateBy { it.id }
    private val nomesNormalizados = alimentos.map { normalizar(it.nome + " " + it.nomeExibido) }

    fun porId(id: Int): Alimento? = porId[id] ?: SUBSTITUTOS[id]?.let { porId[it] }

    /** Mesma tabela, com os alimentos do próprio usuário (marcas, rótulos, cadastros) no lugar dos anteriores. */
    fun comProprios(proprios: List<Alimento>) = Taco(alimentos.filter { it.id < AlimentoProprio.ID_BASE } + proprios)

    /** Busca sem acento e sem diferenciar maiúsculas; todas as palavras digitadas precisam aparecer. */
    fun buscar(texto: String, limite: Int = 50): List<Alimento> {
        // "quente", "frio" etc. não fazem parte do nome da comida: se a busca inteira não achou, tenta sem eles.
        val achados = buscarDireto(texto, limite).ifEmpty {
            val sem = semTemperatura(texto)
            if (sem.isNotBlank() && sem != texto) buscarDireto(sem, limite) else emptyList()
        }
        // Sugestão por associação: "cace" já traz o pão francês (cacetinho), "muss" traz a mozarela (mussarela).
        val digitado = normalizar(texto)
        if (digitado.length < 3) return achados
        val vistos = achados.mapTo(HashSet()) { it.id }
        val extras = apelidosQueComecamCom(digitado).distinct().flatMap { buscarDireto(it, limite) }.filter { vistos.add(it.id) }
        return (achados + extras).take(limite)
    }

    private fun semTemperatura(texto: String): String =
        normalizar(texto).split(" ").filter { it !in PALAVRAS_DE_TEMPERATURA }.joinToString(" ")

    private fun apelidosQueComecamCom(prefixo: String): List<String> =
        FRASES.filter { it.first.startsWith(prefixo) && it.first != prefixo }.map { it.second } +
            SINONIMOS.filter { it.key.startsWith(prefixo) && it.key != prefixo }.flatMap { it.value }

    private fun buscarDireto(texto: String, limite: Int): List<Alimento> {
        var q = " " + normalizar(texto) + " "
        // Nomes regionais com várias palavras viram o nome da tabela.
        for ((apelido, nome) in FRASES) q = q.replace(" $apelido ", " $nome ")
        val palavras = q.trim().split(" ").filter { it.isNotBlank() }
        if (palavras.isEmpty()) return emptyList()
        // Cada palavra vale ela mesma ou um sinônimo (ex.: bolacha = biscoito, aipim = mandioca).
        // Também ignora o gênero no fim da palavra (cozido = cozida, frito = frita).
        val opcoes = palavras.map { p ->
            val raiz = if (p.length > 4 && (p.last() == 'o' || p.last() == 'a')) p.dropLast(1) else p
            listOf(raiz) + (SINONIMOS[p] ?: emptyList())
        }
        return alimentos.indices
            .filter { i -> opcoes.all { ops -> ops.any { nomesNormalizados[i].contains(it) } } }
            .sortedWith(compareBy({ !nomesNormalizados[it].startsWith(palavras[0]) }, { alimentos[it].nome.length }))
            .take(limite)
            .map { alimentos[it] }
    }

    companion object {
        private val PALAVRAS_DE_TEMPERATURA = setOf(
            "quente", "quentinho", "quentinha", "frio", "fria", "friozinho", "morno", "morna", "gelado", "gelada",
        )
        private val FRASES = listOf(
            "pao de agua" to "pao frances", "pao de sal" to "pao frances", "pao careca" to "pao frances",
            "cacetinho" to "pao frances", "cacete" to "pao frances", "carioquinha" to "pao frances",
            "pao de forma" to "forma", "pao bisnaguinha" to "pao leite", "bisnaguinha" to "pao leite",
            "carne seca" to "charque", "carne de sol" to "carne sol", "cachorro quente" to "hot dog", "cafe com leite" to "cafe com leite", "cafe puro" to "cafe preto", "cafe sem acucar" to "cafe preto sem",
            "pao doce" to "pao doce", "massinha" to "pao doce", "pao de batata" to "pao leite",
            // Laranja de umbigo (navel) é a laranja-baía da TACO; vale também a grafia errada "imbigo".
            "laranja de umbigo" to "laranja baia", "laranja umbigo" to "laranja baia", "laranja de imbigo" to "laranja baia",
            "laranja imbigo" to "laranja baia", "laranja bahia" to "laranja baia", "laranja de bahia" to "laranja baia",
            // Laranja-lima-do-céu é a laranja-lima da TACO.
            "laranja do ceu" to "laranja lima", "laranja de ceu" to "laranja lima", "laranja lima do ceu" to "laranja lima",
            // Cortes de carne com nome regional ou de churrascaria: valem o corte parecido da TACO.
            "bife ancho" to "contra file", "bife de chorizo" to "contra file", "entrecot" to "contra file", "entrecote" to "contra file",
            "ancho" to "contra file", "tira de assado" to "costela assada", "assado de tira" to "costela assada",
            "costelinha de porco" to "porco costela assada", "costelinha suina" to "porco costela assada", "costela de porco" to "porco costela",
            "fraldao" to "vazio", "matambre suino" to "matambre de porco", "matambre de cerdo" to "matambre de porco",
            "acai na tigela" to "acai", "peito de peru" to "peru", "refri" to "refrigerante", "gelado" to "picole",
        )
        private val SINONIMOS = mapOf(
            "bolacha" to listOf("biscoito"), "aipim" to listOf("mandioca"), "macaxeira" to listOf("mandioca"),
            "jerimum" to listOf("abobora"), "mexerica" to listOf("tangerina"), "bergamota" to listOf("tangerina"),
            "ponkan" to listOf("tangerina", "ponca"), "massa" to listOf("macarrao"), "macarronada" to listOf("macarrao"),
            "jaba" to listOf("charque"), "visgo" to listOf("tapioca"), "goma" to listOf("tapioca"),
            "salgadinho" to listOf("salgado"), "rapadura" to listOf("rapadura"), "geladinho" to listOf("picole"),
            "sacole" to listOf("picole"), "chopp" to listOf("cerveja"), "chope" to listOf("cerveja"),
            "mamao" to listOf("papaia"), "gelatina" to listOf("gelatina"), "tomate" to listOf("tomate"),
            "yogurte" to listOf("iogurte"),
            // Redes: a grafia sem apóstrofo também acha.
            "mcdonalds" to listOf("mcdonald s"), "mcdonald" to listOf("mcdonald s"), "macdonalds" to listOf("mcdonald s"), "mc" to listOf("mcdonald s"),
            "bobs" to listOf("bob s"), "habibs" to listOf("habib s"), "bk" to listOf("burger king"), "giraffa" to listOf("giraffas"),
            // Sul do Brasil: beijinho é "branquinho" e brigadeiro é "negrinho".
            "umbigo" to listOf("laranja baia"), "imbigo" to listOf("laranja baia"), "umbiguda" to listOf("laranja baia"),
            "toscana" to listOf("linguica porco"), "barriga" to listOf("panceta"), "carneiro" to listOf("cordeiro"),
            "branquinho" to listOf("beijinho"), "negrinho" to listOf("brigadeiro"),
            // Pão francês tem muitos nomes: "careca" sozinho já basta.
            "careca" to listOf("pao frances"), "paozinho" to listOf("pao frances"), "francesinho" to listOf("pao frances"),
            // Cafés: nomes de padaria e regionais.
            "cafezinho" to listOf("cafe preto"), "expresso" to listOf("cafe preto"), "espresso" to listOf("cafe preto"),
            "coado" to listOf("cafe preto"),
            "pingo" to listOf("pingado"), "media" to listOf("cafe com leite"), "mistao" to listOf("cafe com leite"),
            "capuccino" to listOf("cappuccino"), "capuchino" to listOf("cappuccino"), "cappucino" to listOf("cappuccino"),
            "mate" to listOf("chimarrao"), "chimarrao" to listOf("chimarrao"), "mussarela" to listOf("mozarela"), "mucarela" to listOf("mozarela"),
            "muzarela" to listOf("mozarela"), "mozzarela" to listOf("mozarela"), "mozzarella" to listOf("mozarela"),
            "mussarella" to listOf("mozarela"), "catchup" to listOf("ketchup"), "nescau" to listOf("achocolatado"),
            "ovomaltine" to listOf("achocolatado"), "linguica" to listOf("linguica"), "yogurt" to listOf("iogurte"), "creme" to listOf("creme"),
            // Grãos e sementes: grafias comuns.
            "psilio" to listOf("psyllium"), "psillium" to listOf("psyllium"), "psylium" to listOf("psyllium"),
            "psilium" to listOf("psyllium"), "pisilio" to listOf("psyllium"), "quinua" to listOf("quinoa"),
            "linhassa" to listOf("linhaca"), "amendoas" to listOf("amendoa"), "passas" to listOf("passa"),
            "castanha do para" to listOf("castanha do brasil"), "colageno" to listOf("colageno"),
        )

        private val json = Json { ignoreUnknownKeys = true }

        /**
         * Itens da TACO sem calorias na tabela original (não analisados) valiam 0 kcal e enganavam o usuário.
         * Saem da busca; os leites ganham versões nossas (ver [Extras]) e os ids antigos apontam para elas.
         */
        private val SEM_DADOS = setOf(450, 457, 458, 591)
        private val SUBSTITUTOS = mapOf(457 to Extras.LEITE_DESNATADO_UHT, 458 to Extras.LEITE_INTEGRAL_UHT)

        fun deJson(texto: String) =
            Taco((json.decodeFromString<ArquivoTaco>(texto).alimentos.filter { it.id !in SEM_DADOS } + Extras.todos).map { it.copy(liquido = ehLiquido(it.nome, it.categoria)) } + Redes.todos)

        fun normalizar(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
                .replace(Regex("\\p{M}+"), "")
                .replace(Regex("[^a-z0-9 ]"), " ")
                .replace(Regex(" +"), " ")
                .trim()
    }
}

package br.app.pratocerto.dados

/**
 * Porção que entra já preenchida ao escolher um alimento: o que uma pessoa costuma comer ou beber de uma vez
 * (1 fatia de queijo ≈ 20 g, então 2 fatias = 40 g; 1 dose de whey = 30 g; 1 pão francês = 50 g; 1 copo = 200 ml).
 * São valores de partida: a pessoa ajusta no + e −, e o app passa a sugerir o que ela mais usa.
 */
private val REGRAS_SOLIDOS: List<Pair<Regex, Double>> = listOf(
    // Suplementos
    "creatina" to 5.0,
    "psyllium" to 5.0,
    "colageno" to 10.0,
    "acai na tigela" to 300.0,
    "cacau em po" to 10.0,
    "em flocos" to 30.0,
    "panqueca" to 150.0,
    "crepioca" to 100.0,
    "marmita|prato feito" to 400.0,
    "sopa|canja|caldo verde|caldo de mocoto|creme de abobora|caldeirada" to 300.0,
    "lasanha|canelone|ravioli|nhoque|risoto|escondidinho|empadao|bacalhoada|bobo de camarao" to 250.0,
    "cachorro quente|x salada|x tudo|x egg|x burguer|bauru|beirute|sanduiche|misto quente|wrap|hamburguer de lanchonete" to 180.0,
    "sushi|hot roll" to 150.0,
    "temaki" to 120.0,
    "churrasco" to 200.0,
    "salada de frutas" to 150.0,
    "pudim|mousse|pave|torta de limao|churros|sonho|rolinho primavera" to 80.0,
    "brownie" to 50.0,
    "vinagrete" to 30.0,
    "hipercalorico" to 100.0,
    "whey|proteina|albumina|caseina|isolado|hidrolisado" to 30.0,
    "barra de proteina" to 40.0,
    "barra de cereal" to 25.0,
    "pasta de amendoim" to 15.0,
    // Pós e concentrados
    "leite condensado|doce de leite" to 20.0,
    "(^| )po( |$)" to 20.0,
    // Pães e afins
    "pao de queijo" to 40.0,
    "pao de hamburguer|pao de hot dog|pao sirio|pao arabe" to 60.0,
    "pao|massinha" to 50.0,
    "tapioca|beiju" to 50.0,
    "torrada" to 20.0,
    "biscoito|bolacha" to 30.0,
    "bolo" to 60.0,
    "brigadeiro|paçoca|pacoca|pe de moleque" to 20.0,
    "chocolate" to 25.0,
    "sorvete|picole" to 100.0,
    "geleia|mel|acucar|rapadura" to 10.0,
    // Laticínios, frios e ovos
    "requeijao|cream cheese" to 30.0,
    "iogurte" to 170.0,
    "queijo" to 40.0,
    "presunto|peito de peru|peru fatiado|mortadela|salame|apresuntado" to 30.0,
    "salsicha" to 50.0,
    "bacon|toucinho" to 20.0,
    "linguica|calabresa" to 80.0,
    "omelete" to 100.0,
    "(^| )ovo" to 50.0,
    // Gorduras e sementes
    "oleo|azeite|manteiga|margarina|maionese|ketchup|molho" to 10.0,
    "chia|linhaca|gergelim|semente de girassol|semente de abobora" to 10.0,
    "coco ralado|farelo de aveia" to 10.0,
    "uva passa|tamara" to 30.0,
    "aveia|granola" to 30.0,
    "castanha|nozes|amendoa|amendoim|pistache|avela|macadamia" to 30.0,
    // Comidas feitas
    "coxinha|pastel|empada|quibe|kibe|esfiha|salgado|enroladinho|bolinha de queijo|risole|croquete|joelho" to 80.0,
    "pizza|hamburguer" to 100.0,
    "escondidinho|galinhada|lasanha|macarrao|espaguete|strogonoff|feijoada|parmegiana|moqueca" to 150.0,
    "farofa" to 30.0,
    "arroz" to 120.0,
    "feijao tropeiro" to 100.0,
    "feijao|lentilha|grao de bico|ervilha|tofu" to 100.0,
    "peixe|tilapia|salmao|sardinha|atum|pescada|camarao" to 100.0,
    "frango|carne|bife|file|patinho|alcatra|picanha|costela|porco|peru" to 120.0,
    "alface|rucula|agriao|couve|repolho|salada|tomate|pepino|cenoura|beterraba" to 60.0,
    "melancia|melao|mamao" to 150.0,
    "maca|pera|laranja|manga|abacaxi" to 130.0,
    "banana|uva|morango|abacate|kiwi|fruta" to 100.0,
    "batata|mandioca|aipim|inhame|cuscuz|milho" to 100.0,
).map { (r, g) -> Regex(r) to g }

private val REGRAS_LIQUIDOS: List<Pair<Regex, Double>> = listOf(
    "cafe preto|cafezinho|expresso|cafe infusao" to 50.0,
    "cafe com leite|pingado|cappuccino|cafe" to 150.0,
    "refrigerante|cerveja|isotonico|energetico|bebida isotonica" to 350.0,
    "vinho" to 150.0,
    "vitamina|acai" to 300.0,
    "cha|chimarrao" to 200.0,
).map { (r, g) -> Regex(r) to g }

private val POR_CATEGORIA = mapOf(
    "Carnes e derivados" to 120.0,
    "Verduras, hortaliças e derivados" to 60.0,
    "Frutas e derivados" to 100.0,
    "Cereais e derivados" to 100.0,
    "Pescados e frutos do mar" to 100.0,
    "Alimentos preparados" to 150.0,
    "Leguminosas e derivados" to 100.0,
    "Leite e derivados" to 100.0,
    "Produtos açucarados" to 20.0,
    "Gorduras e óleos" to 10.0,
    "Nozes e sementes" to 30.0,
    "Ovos e derivados" to 50.0,
    "Miscelâneas" to 10.0,
    "Suplementos" to 30.0,
)

/** Porção de partida (em g, ou ml nas bebidas) para um alimento pelo nome e categoria. */
fun porcaoPadrao(nome: String, categoria: String, liquido: Boolean): Double {
    val n = Taco.normalizar(nome)
    if (liquido) {
        return REGRAS_LIQUIDOS.firstOrNull { it.first.containsMatchIn(n) }?.second ?: 200.0
    }
    return REGRAS_SOLIDOS.firstOrNull { it.first.containsMatchIn(n) }?.second
        ?: POR_CATEGORIA[categoria]
        ?: 100.0
}

fun porcaoPadrao(a: Alimento): Double = porcaoPadrao(a.nome, a.categoria, a.liquido)

/**
 * Porção de um produto de marca: usa a da embalagem se for razoável. Número de embalagem inteira (ex.: pote de whey de 400 g)
 * ou fora do normal é trocado pela porção típica daquele tipo de alimento.
 */
fun porcaoDoProduto(nome: String, liquido: Boolean, daEmbalagem: Double?): Double {
    val tipica = porcaoPadrao(nome, "", liquido)
    val n = Taco.normalizar(nome)
    val suplemento = Regex("whey|proteina|creatina|albumina|caseina|hipercalorico|pre treino|bcaa").containsMatchIn(n)
    if (suplemento) return tipica
    val d = daEmbalagem ?: return tipica
    // Aceita até 2,5× a porção típica (ex.: 300 g de lasanha congelada, que é uma refeição inteira).
    return if (d >= 3 && d <= maxOf(tipica * 2.5, 60.0)) d else tipica
}

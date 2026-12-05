package br.com.plateview.app.dados

/**
 * Porção que entra já preenchida ao escolher um alimento: o que uma pessoa costuma comer ou beber de uma vez
 * (1 fatia de queijo ≈ 20 g, então 2 fatias = 40 g; 1 dose de whey = 30 g; 1 pão francês = 50 g; 1 copo = 200 ml).
 * São valores de partida: a pessoa ajusta no + e −, e o app passa a sugerir o que ela mais usa.
 */
private val REGRAS_SOLIDOS: List<Pair<Regex, Double>> = listOf(
    // Petiscos, doces e lanches específicos (antes das regras gerais)
    "espetinho|churrasquinho|kafta" to 80.0,
    "torresmo|pururuca" to 30.0,
    "pipoca" to 30.0,
    "pamonha" to 150.0,
    "milho verde cozido|milho verde refogado" to 150.0,
    "mingau|creme de milho" to 200.0,
    "cupcake" to 80.0,
    "donut|rosquinha" to 70.0,
    "croissant" to 60.0,
    "panetone|chocotone" to 80.0,
    "cajuzinho|olho de sogra|bem casado|maria mole|suspiro|trufa|bombom|sequilho|biscoito amanteigado|dadinho" to 25.0,
    "bananada|rabanada|mil folhas|pastel de nata|bomba de chocolate|carolina|cartola|banana frita" to 60.0,
    "batata frita|onion rings|aneis de cebola|provolone|tabua de frios" to 80.0,
    "batata palha" to 20.0,
    "mix de castanhas" to 30.0,
    "pao de alho" to 50.0,
    "caldinho de feijao" to 150.0,
    "milkshake" to 300.0,
    "leitao|pato|chester|codorna assada|peru assado" to 150.0,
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
    "brigadeiro|beijinho|queijadinha|paçoca|pacoca|pe de moleque" to 20.0,
    "romeu e julieta|goiabada|cocada" to 40.0,
    "acaraje completo" to 150.0,
    "acaraje|abara" to 100.0,
    "bolinho de bacalhau" to 40.0,
    "buchada|tutu|pirao" to 150.0,
    "cuscuz" to 150.0,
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

fun porcaoPadrao(a: Alimento): Double = a.porcaoPadraoG ?: porcaoPadrao(a.nome, a.categoria, a.liquido)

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

/**
 * Medida caseira de um alimento: "1 ovo = 50 g", "1 fatia = 20 g". Deixa a pessoa dizer a quantidade sem balança;
 * o app calcula o peso. São valores médios, a pessoa ainda pode digitar os gramas.
 */
data class Medida(val singular: String, val plural: String, val gramas: Double) {
    fun rotulo(quantidade: Double): String = if (quantidade == 1.0) singular else plural
}

private fun m(singular: String, plural: String, gramas: Double) = Medida(singular, plural, gramas)

private val COLHER_SOPA = { g: Double -> m("colher de sopa", "colheres de sopa", g) }
private val COLHER_CHA = { g: Double -> m("colher de chá", "colheres de chá", g) }

private val MEDIDAS_SOLIDOS: List<Pair<Regex, List<Medida>>> = listOf(
    // Ovos
    "^ovo.* clara" to listOf(m("clara", "claras", 33.0)),
    "^ovo.* gema" to listOf(m("gema", "gemas", 17.0)),
    "^ovo de codorna" to listOf(m("ovo", "ovos", 10.0)),
    "^ovo( de galinha)? inteiro" to listOf(m("ovo", "ovos", 50.0)),
    "^omelete" to listOf(m("omelete", "omeletes", 100.0)),
    // Pães e salgados
    "^torrada( |$)" to listOf(m("torrada", "torradas", 8.0)),
    "^pao (de |trigo )?(trigo )?(frances|de sal|careca)" to listOf(m("pãozinho", "pãezinhos", 50.0)),
    "^pao de queijo" to listOf(m("pão de queijo", "pães de queijo", 20.0)),
    "^pao de (hamburguer|hot dog)" to listOf(m("pão", "pães", 60.0)),
    "^pao .*(forma|integral|centeio|light|multigraos)" to listOf(m("fatia", "fatias", 25.0)),
    "^coxinha" to listOf(m("coxinha", "coxinhas", 70.0)),
    "^pastel.* frito" to listOf(m("pastel", "pastéis", 80.0)),
    "^esfiha" to listOf(m("esfiha", "esfihas", 80.0)),
    "^kibe" to listOf(m("kibe", "kibes", 60.0)),
    "^empada|^empadinha" to listOf(m("empada", "empadas", 50.0)),
    "^(brigadeiro|beijinho)" to listOf(m("brigadeiro", "brigadeiros", 20.0)),
    "^queijadinha" to listOf(m("queijadinha", "queijadinhas", 25.0)),
    "^acaraje completo" to listOf(m("acarajé", "acarajés", 150.0)),
    "^(acaraje|abara)( |$)" to listOf(m("unidade", "unidades", 100.0)),
    "^bolinho de bacalhau" to listOf(m("bolinho", "bolinhos", 40.0)),
    "^goiabada" to listOf(m("fatia", "fatias", 30.0)),
    "^bolo pronto" to listOf(m("fatia", "fatias", 60.0)),
    "^pizza" to listOf(m("fatia", "fatias", 100.0)),
    "^hamburguer" to listOf(m("hambúrguer", "hambúrgueres", 90.0)),
    "^salsicha" to listOf(m("salsicha", "salsichas", 50.0)),
    // Frutas e legumes (só o alimento inteiro, não suco, doce ou molho)
    "^banana (da terra|terra)" to listOf(m("banana", "bananas", 100.0)),
    "^banana (figo|maca|nanica|ouro|pacova|prata)" to listOf(m("banana", "bananas", 70.0)),
    "^maca .* cru" to listOf(m("maçã", "maçãs", 130.0)),
    "^laranja .* crua" to listOf(m("laranja", "laranjas", 150.0)),
    "^(tangerina|mexerica) .* crua" to listOf(m("tangerina", "tangerinas", 100.0)),
    "^pera .* crua" to listOf(m("pera", "peras", 140.0)),
    "^kiwi cru" to listOf(m("kiwi", "kiwis", 75.0)),
    "^morango cru" to listOf(m("morango", "morangos", 12.0)),
    "^mamao (formosa|papaia) cru" to listOf(m("fatia", "fatias", 100.0)),
    "^melancia crua" to listOf(m("fatia", "fatias", 200.0)),
    "^melao cru" to listOf(m("fatia", "fatias", 150.0)),
    "^abacaxi cru" to listOf(m("fatia", "fatias", 75.0)),
    "^tomate (com semente|salada)" to listOf(m("tomate", "tomates", 100.0)),
    "^cenoura (cozida|crua)" to listOf(m("cenoura", "cenouras", 80.0)),
    "^batata (inglesa|doce|baroa) (cozida|crua)" to listOf(m("batata", "batatas", 130.0)),
    "^azeitona" to listOf(m("azeitona", "azeitonas", 4.0)),
    // Suplementos e barras
    "^barra de proteina" to listOf(m("barra", "barras", 40.0)),
    "^barra de cereal" to listOf(m("barra", "barras", 25.0)),
    "^(whey|proteina|albumina|caseina|isolado|hidrolisado|hipercalorico)" to listOf(m("dose", "doses", 30.0)),
    "^creatina" to listOf(m("dose", "doses", 5.0)),
    // Frios e laticínios
    "^queijo (minas|mozarela|mussarela|prato|pasteurizado|coalho)" to listOf(m("fatia", "fatias", 20.0)),
    "^requeijao|^cream cheese" to listOf(COLHER_SOPA(30.0)),
    "^(presunto|peito de peru|peru fatiado|apresuntado|salame)" to listOf(m("fatia", "fatias", 15.0)),
    "^mortadela" to listOf(m("fatia", "fatias", 20.0)),
    "^iogurte" to listOf(m("pote", "potes", 170.0)),
    // Grãos e acompanhamentos já cozidos
    "^arroz .*cozido" to listOf(COLHER_SOPA(25.0)),
    "^(feijao|lentilha|grao de bico) .*coz" to listOf(m("concha", "conchas", 100.0), COLHER_SOPA(20.0)),
    "^(aveia|granola)" to listOf(COLHER_SOPA(15.0)),
    "^(chia|linhaca|gergelim)" to listOf(COLHER_SOPA(10.0)),
    // Colheres: pastas, gorduras, doces
    "^pasta de amendoim" to listOf(COLHER_SOPA(15.0)),
    "^(manteiga|margarina)" to listOf(COLHER_SOPA(12.0), COLHER_CHA(5.0)),
    "^(azeite|oleo)" to listOf(COLHER_SOPA(13.0), COLHER_CHA(5.0)),
    "^mel (de abelha)?$|^mel de abelha|^geleia de" to listOf(COLHER_SOPA(20.0), COLHER_CHA(7.0)),
    "^acucar" to listOf(COLHER_SOPA(15.0), COLHER_CHA(5.0)),
    "^leite condensado|^doce de leite" to listOf(COLHER_SOPA(20.0)),
).map { Regex(it.first) to it.second }

private val MEDIDAS_LIQUIDOS: List<Pair<Regex, List<Medida>>> = listOf(
    "^cafe( infusao| coado)" to listOf(m("cafezinho", "cafezinhos", 50.0), m("xícara", "xícaras", 150.0)),
    "^cerveja" to listOf(m("lata", "latas", 350.0), m("copo", "copos", 300.0)),
    "^refrigerante" to listOf(m("lata", "latas", 350.0), m("copo", "copos", 200.0)),
    "^vinho" to listOf(m("taça", "taças", 150.0)),
    "^agua( |$)|^coco agua|^agua de coco" to listOf(m("copo", "copos", 200.0), m("garrafa", "garrafas", 500.0)),
    "^leite (de vaca|de cabra|fermentado|integral|desnatado)|^vitamina" to listOf(m("copo", "copos", 200.0), m("xícara", "xícaras", 240.0)),
    "^suco|(^| )suco( |$)|^cha( |$)" to listOf(m("copo", "copos", 200.0)),
).map { Regex(it.first) to it.second }

/** Medidas caseiras para o alimento (vazio se não há uma medida confiável: aí só gramas ou ml). */
fun medidasCaseiras(nome: String, liquido: Boolean): List<Medida> {
    val n = Taco.normalizar(nome)
    val regras = if (liquido) MEDIDAS_LIQUIDOS else MEDIDAS_SOLIDOS
    return regras.firstOrNull { it.first.containsMatchIn(n) }?.second.orEmpty()
}

/** Tenta primeiro o nome que a pessoa vê (ex.: "Pão francês") e depois o nome da tabela. */
fun medidasCaseiras(a: Alimento): List<Medida> =
    medidasCaseiras(a.nomeExibido, a.liquido).ifEmpty { medidasCaseiras(a.nome, a.liquido) }

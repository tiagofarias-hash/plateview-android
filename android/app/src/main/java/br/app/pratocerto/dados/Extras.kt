package br.app.pratocerto.dados

/**
 * Alimentos que a tabela TACO não tem, muito usados por quem treina.
 * Valores típicos de rótulo por 100 g; confira o rótulo do seu produto.
 * Os ids começam em 1000 para nunca bater com os da TACO.
 */
object Extras {
    const val WHEY = 1001
    const val CREATINA = 1002
    const val PASTA_AMENDOIM = 1003
    const val ALBUMINA = 1004
    const val HIPERCALORICO = 1005
    const val LEITE_INTEGRAL_UHT = 1145
    const val LEITE_DESNATADO_UHT = 1146

    private fun a(id: Int, nome: String, kcal: Double, p: Double, c: Double, g: Double, f: Double, cat: String = "Suplementos") =
        Alimento(id, nome, cat, kcal, p, c, g, f, null)

    /** Comidas do dia a dia (e nomes regionais) que a TACO não traz. Valores típicos por 100 g. */
    private val comuns = listOf(
        a(1101, "Pão doce, massinha", 320.0, 8.0, 58.0, 5.5, 2.0, "Pães"),
        a(1102, "Pão de leite", 300.0, 9.0, 52.0, 6.0, 2.0, "Pães"),
        a(1103, "Pão de hambúrguer", 270.0, 9.0, 49.0, 4.0, 2.5, "Pães"),
        a(1104, "Pão de hot dog, cachorro-quente", 270.0, 9.0, 50.0, 3.5, 2.0, "Pães"),
        a(1105, "Pão sírio, árabe", 275.0, 9.0, 56.0, 1.2, 2.0, "Pães"),
        a(1106, "Tapioca, goma hidratada, beiju", 240.0, 0.0, 60.0, 0.0, 0.5, "Cereais"),
        a(1107, "Queijo coalho", 330.0, 22.0, 3.0, 26.0, 0.0, "Laticínios"),
        a(1108, "Requeijão cremoso", 257.0, 9.6, 2.5, 23.5, 0.0, "Laticínios"),
        a(1109, "Cream cheese", 342.0, 6.0, 4.0, 34.0, 0.0, "Laticínios"),
        a(1110, "Iogurte grego, natural", 97.0, 9.0, 4.0, 5.0, 0.0, "Laticínios"),
        a(1111, "Salsicha, cozida", 250.0, 11.0, 3.0, 22.0, 0.0, "Carnes"),
        a(1112, "Carne de sol, cozida", 250.0, 27.0, 0.0, 15.0, 0.0, "Carnes"),
        a(1113, "Pizza de mussarela", 270.0, 11.0, 33.0, 10.0, 2.0, "Preparações"),
        a(1114, "Esfiha de carne, aberta", 270.0, 11.0, 34.0, 10.0, 2.0, "Preparações"),
        a(1115, "Macarrão, espaguete, cozido", 158.0, 5.8, 31.0, 0.9, 1.8, "Cereais"),
        a(1116, "Feijoada", 150.0, 8.0, 10.0, 8.0, 3.0, "Preparações"),
        a(1117, "Strogonoff de frango", 160.0, 12.0, 5.0, 10.0, 0.5, "Preparações"),
        a(1118, "Frango à parmegiana", 230.0, 18.0, 12.0, 12.0, 1.0, "Preparações"),
        a(1119, "Moqueca de peixe", 120.0, 13.0, 3.0, 6.0, 0.5, "Preparações"),
        a(1120, "Purê de batata", 90.0, 2.0, 14.0, 3.0, 1.2, "Preparações"),
        a(1121, "Nuggets de frango", 270.0, 14.0, 18.0, 16.0, 1.0, "Preparações"),
        a(1122, "Brigadeiro", 400.0, 5.0, 60.0, 15.0, 1.0, "Doces"),
        a(1123, "Sorvete de creme", 205.0, 3.5, 24.0, 11.0, 0.0, "Doces"),
        a(1124, "Picolé de fruta, geladinho", 80.0, 0.4, 19.0, 0.3, 0.0, "Doces"),
        a(1125, "Bolo simples, fatia", 350.0, 5.0, 55.0, 12.0, 1.0, "Doces"),
        a(1126, "Bolinho de chuva", 330.0, 5.0, 48.0, 13.0, 1.5, "Doces"),
        a(1127, "Doce de leite", 315.0, 5.5, 59.0, 7.0, 0.0, "Doces"),
        a(1128, "Granola", 420.0, 10.0, 66.0, 13.0, 7.0, "Cereais"),
        a(1129, "Barra de cereal", 390.0, 5.0, 70.0, 10.0, 4.0, "Cereais"),
        a(1130, "Barra de proteína", 360.0, 30.0, 35.0, 12.0, 5.0, "Suplementos"),
        a(1131, "Vinho tinto", 85.0, 0.1, 2.7, 0.0, 0.0, "Bebidas"),
        a(1132, "Queijo provolone", 351.0, 26.0, 2.0, 26.0, 0.0, "Laticínios"),
        a(1133, "Ketchup", 100.0, 1.2, 25.0, 0.1, 0.3, "Molhos"),
        a(1134, "Bacon, frito", 541.0, 37.0, 1.4, 42.0, 0.0, "Carnes"),
        a(1135, "Linguiça calabresa, frita", 300.0, 16.0, 2.0, 26.0, 0.0, "Carnes"),
        a(1136, "Tilápia, filé, grelhado", 128.0, 26.0, 0.0, 2.7, 0.0, "Pescados"),
        a(1137, "Chia, semente", 486.0, 17.0, 42.0, 31.0, 34.0, "Sementes"),
        a(1138, "Nozes", 654.0, 15.0, 14.0, 65.0, 6.7, "Oleaginosas"),
        a(1139, "Leite em pó integral, Ninho", 497.0, 26.0, 38.0, 27.0, 0.0, "Laticínios"),
        a(1140, "Peito de peru, fatiado", 103.0, 17.0, 2.0, 2.5, 0.0, "Carnes"),
        // Leites: valores típicos de leite UHT por 100 ml. A marca muda pouco; para o valor exato do rótulo, busque a marca.
        a(1141, "Leite semidesnatado, UHT", 46.0, 3.2, 4.7, 1.6, 0.0, "Laticínios"),
        a(1142, "Leite integral, sem lactose", 61.0, 3.1, 4.6, 3.2, 0.0, "Laticínios"),
        a(1143, "Leite semidesnatado, sem lactose", 46.0, 3.1, 4.7, 1.6, 0.0, "Laticínios"),
        a(1144, "Leite desnatado, sem lactose", 34.0, 3.2, 4.8, 0.2, 0.0, "Laticínios"),
        // Cafés e bebidas quentes, por 100 ml, valores típicos (xícara de café com ~1 colher de chá de açúcar = "com açúcar").
        a(1150, "Café preto, coado, sem açúcar", 2.0, 0.1, 0.3, 0.0, 0.0, "Bebidas"),
        a(1151, "Café preto, coado, com açúcar", 42.0, 0.1, 10.3, 0.0, 0.0, "Bebidas"),
        a(1152, "Café com leite, sem açúcar", 32.0, 1.6, 2.5, 1.6, 0.0, "Bebidas"),
        a(1153, "Café com leite, com açúcar", 52.0, 1.6, 7.5, 1.6, 0.0, "Bebidas"),
        a(1154, "Pingado (café com pingo de leite), sem açúcar", 14.0, 0.7, 1.3, 0.6, 0.0, "Bebidas"),
        a(1155, "Cappuccino, preparado", 55.0, 1.5, 9.0, 1.5, 0.0, "Bebidas"),
        a(1156, "Chimarrão, erva-mate", 1.0, 0.0, 0.2, 0.0, 0.0, "Bebidas"),
        a(1157, "Whey protein isolado, pó", 375.0, 88.0, 3.0, 1.5, 0.0, "Suplementos"),
        a(1158, "Whey protein hidrolisado, pó", 380.0, 82.0, 7.0, 3.0, 0.0, "Suplementos"),
        a(LEITE_INTEGRAL_UHT, "Leite de vaca integral, UHT", 61.0, 3.1, 4.6, 3.2, 0.0, "Laticínios"),
        a(LEITE_DESNATADO_UHT, "Leite de vaca desnatado, UHT", 35.0, 3.4, 4.9, 0.2, 0.0, "Laticínios"),
    )

    val todos = listOf(
        a(WHEY, "Whey protein, concentrado, pó", 400.0, 78.0, 8.0, 6.0, 0.0),
        a(CREATINA, "Creatina monohidratada, pó", 0.0, 0.0, 0.0, 0.0, 0.0),
        a(PASTA_AMENDOIM, "Pasta de amendoim", 590.0, 25.0, 20.0, 50.0, 6.0),
        a(ALBUMINA, "Albumina, pó", 370.0, 80.0, 5.0, 1.0, 0.0),
        a(HIPERCALORICO, "Hipercalórico, pó", 380.0, 15.0, 75.0, 2.5, 1.0),
    ) + comuns
}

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

    private fun a(id: Int, nome: String, kcal: Double, p: Double, c: Double, g: Double, f: Double) =
        Alimento(id, nome, "Suplementos", kcal, p, c, g, f, null)

    val todos = listOf(
        a(WHEY, "Whey protein, concentrado, pó", 400.0, 78.0, 8.0, 6.0, 0.0),
        a(CREATINA, "Creatina monohidratada, pó", 0.0, 0.0, 0.0, 0.0, 0.0),
        a(PASTA_AMENDOIM, "Pasta de amendoim", 590.0, 25.0, 20.0, 50.0, 6.0),
        a(ALBUMINA, "Albumina, pó", 370.0, 80.0, 5.0, 1.0, 0.0),
        a(HIPERCALORICO, "Hipercalórico, pó", 380.0, 15.0, 75.0, 2.5, 1.0),
    )
}

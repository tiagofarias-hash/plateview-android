package br.com.plateview.app

import androidx.compose.runtime.Composable
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import br.com.plateview.app.dados.Alimento
import br.com.plateview.app.dados.ItemDiario
import br.com.plateview.app.dados.Taco
import br.com.plateview.app.dados.porcao
import br.com.plateview.app.assinatura.EstadoAssinatura
import br.com.plateview.app.assinatura.TipoAssinatura
import br.com.plateview.app.ui.ModoAssinatura
import br.com.plateview.app.ui.Plano
import br.com.plateview.app.ui.Precos
import br.com.plateview.app.ui.TelaAssinatura
import br.com.plateview.app.ui.TelaBusca
import br.com.plateview.app.ui.TelaDiario
import br.com.plateview.app.ui.TelaRevisao
import br.com.plateview.app.ui.TemaPlateView
import br.com.plateview.app.ui.TelaConta
import br.com.plateview.app.ui.TelaMeta
import br.com.plateview.app.ui.TelaCelebracao
import br.com.plateview.app.dados.Celebracao
import br.com.plateview.app.dados.Mensagens
import br.com.plateview.app.ui.TelaInfoNutricional
import br.com.plateview.app.dados.AlimentoFrequente
import br.com.plateview.app.dados.Perfil
import br.com.plateview.app.dados.Sexo
import br.com.plateview.app.dados.Treino
import br.com.plateview.app.ui.TelaHistorico
import br.com.plateview.app.dados.Exemplo
import br.com.plateview.app.dados.Extras
import br.com.plateview.app.dados.ResumoDia
import androidx.compose.ui.graphics.asImageBitmap
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestName
import java.io.File
import java.time.LocalDate

/**
 * Capturas de tela das telas principais, em modo claro e escuro.
 * Rode `./gradlew recordRoborazziDebug`; as imagens ficam em app/build/outputs/roborazzi.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class CapturasTest {
    @get:Rule
    val nomeTeste = TestName()

    private val taco = Taco.deJson(File("../../data/taco.json").readText())
    private val hoje = LocalDate.of(2026, 11, 30)

    private fun item(id: Long, refeicao: String, tacoId: Int, gramas: Double): ItemDiario {
        val a = taco.porId(tacoId)!!
        val n = a.porcao(gramas)
        return ItemDiario(
            id = id, data = hoje.toString(), refeicao = refeicao, tacoId = tacoId,
            nome = a.nome.split(",").take(2).joinToString(","), gramas = gramas,
            kcal = n.kcal, proteinaG = n.proteinaG, carboidratoG = n.carboidratoG, gorduraG = n.gorduraG, fibraG = n.fibraG,
        )
    }

    private fun buscarId(prefixo: String): Alimento = taco.alimentos.first { it.nome.startsWith(prefixo) }

    private val itensDia by lazy {
        listOf(
            item(1, "Café da manhã", buscarId("Pão, trigo, francês").id, 50.0),
            item(2, "Café da manhã", buscarId("Banana, prata").id, 90.0),
            item(3, "Almoço", 3, 150.0),
            item(4, "Almoço", buscarId("Feijão, carioca, cozido").id, 120.0),
            item(5, "Almoço", buscarId("Frango, peito, sem pele, grelhado").id, 120.0),
        )
    }

    private fun revisao() = Revisao(
        itens = listOf(
            ItemRevisao(1, taco.porId(3), "Arroz branco", 150.0, "alta"),
            ItemRevisao(2, buscarId("Feijão, carioca, cozido"), "Feijão carioca", 100.0, "alta"),
            ItemRevisao(3, buscarId("Frango, peito, sem pele, grelhado"), "Peito de frango grelhado", 120.0, "media"),
            ItemRevisao(4, null, "Molho da casa", 30.0, "baixa"),
        ),
        observacao = "A farofa ficou parcialmente escondida. Confira se ela está na lista.",
        refeicao = "Almoço",
    )

    private fun captura(escuro: Boolean, conteudo: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/${nomeTeste.methodName}.png") { TemaPlateView(escuro = escuro) { conteudo() } }
    }

    @Composable
    private fun Diario(vazio: Boolean = false) = TelaDiario(
        dia = hoje, hoje = hoje, itens = if (vazio) emptyList() else itensDia, meta = 2000,
        aguaMl = if (vazio) 0 else 1200, metaAguaMl = 2800, progresso = if (vazio) null else progressoExemplo,
        onDiaAnterior = {}, onProximoDia = {}, onEditarMeta = {}, onApagar = {}, onCamera = {}, onGaleria = {}, onBuscar = {},
    )

    @Composable
    private fun Revisao_(carregando: Boolean = false) = TelaRevisao(
        r = if (carregando) Revisao(carregando = true) else revisao(), foto = null,
        onCancelar = {}, onSalvar = {}, onRefeicao = {}, onGramas = { _, _ -> }, onRemover = {}, onTrocar = {}, onAdicionar = {},
    )

    @Composable
    private fun Busca(texto: String) = TelaBusca(
        texto = texto, onTexto = {}, resultados = taco.buscar(texto), onEscolher = {}, onFechar = {}, focarAoAbrir = false,
    )


    // ---- Capturas para o Instagram ("Como usa"): prato de arroz, feijão, frango e salada ----
    /** Foto do prato: usa src/test/resources/prato.jpg se existir; senão desenha uma ilustração simples. */
    private fun fotoPrato(): androidx.compose.ui.graphics.ImageBitmap {
        val arquivo = File("src/test/resources/prato.jpg")
        if (arquivo.exists()) return android.graphics.BitmapFactory.decodeFile(arquivo.path).asImageBitmap()
        val w = 1200; val h = 900
        val bmp = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val tinta = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        fun cor(v: Int) { tinta.color = v }
        cor(0xFFB98B5A.toInt()); c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), tinta)
        cor(0xFFA67A4B.toInt()); for (i in 0 until h step 90) c.drawRect(0f, i.toFloat(), w.toFloat(), i + 6f, tinta)
        cor(0x33000000); c.drawCircle(w / 2f + 14, h / 2f + 22, 400f, tinta)
        cor(0xFFFFFFFF.toInt()); c.drawCircle(w / 2f, h / 2f, 400f, tinta)
        cor(0xFFF1EFEA.toInt()); c.drawCircle(w / 2f, h / 2f, 300f, tinta)
        cor(0xFFFAF8F2.toInt()); c.drawOval(android.graphics.RectF(330f, 250f, 640f, 520f), tinta)
        cor(0xFF4A2A18.toInt()); c.drawOval(android.graphics.RectF(640f, 270f, 880f, 500f), tinta)
        cor(0xFF6B3A1F.toInt()); for (k in 0 until 14) c.drawCircle(670f + (k % 5) * 40f, 300f + (k / 5) * 60f, 20f, tinta)
        cor(0xFFD9A55B.toInt()); c.drawOval(android.graphics.RectF(380f, 540f, 700f, 740f), tinta)
        cor(0xFFC4883A.toInt()); for (k in 0 until 5) c.drawRect(410f + k * 52f, 570f, 424f + k * 52f, 710f, tinta)
        cor(0xFF3F9A47.toInt()); c.drawOval(android.graphics.RectF(720f, 540f, 900f, 720f), tinta)
        cor(0xFFD93A2B.toInt()); c.drawCircle(780f, 600f, 26f, tinta); c.drawCircle(850f, 660f, 26f, tinta)
        return bmp.asImageBitmap()
    }

    private fun itensComoUsa() = listOf(
        ItemRevisao(1, taco.porId(3), "Arroz branco", 150.0, "alta"),
        ItemRevisao(2, buscarId("Feijão, carioca, cozido"), "Feijão carioca", 100.0, "alta"),
        ItemRevisao(3, buscarId("Frango, peito, sem pele, grelhado"), "Frango grelhado", 120.0, "alta"),
        ItemRevisao(4, taco.alimentos.first { it.nome.startsWith("Alface") }, "Salada de alface", 40.0, "media"),
    )

    @Composable
    private fun ComoUsaRevisao(r: Revisao, foto: androidx.compose.ui.graphics.ImageBitmap?) = TelaRevisao(
        r = r, foto = foto,
        onCancelar = {}, onSalvar = {}, onRefeicao = {}, onGramas = { _, _ -> }, onRemover = {}, onTrocar = {}, onAdicionar = {},
    )

    @Test fun comoUsa1Analisando() = captura(false) {
        ComoUsaRevisao(Revisao(carregando = true, refeicao = "Almoço"), fotoPrato())
    }
    @Test fun comoUsa2Confira() = captura(false) {
        ComoUsaRevisao(Revisao(itens = itensComoUsa(), refeicao = "Almoço"), fotoPrato())
    }
    @Test fun comoUsa3Edicao() = captura(false) {
        ComoUsaRevisao(Revisao(itens = itensComoUsa().take(2), refeicao = "Almoço"), null)
    }
    @Test fun comoUsa4Diario() = captura(false) {
        val salada = taco.alimentos.first { it.nome.startsWith("Alface") }
        val itens = itensDia + item(6, "Almoço", salada.id, 40.0)
        TelaDiario(
            dia = hoje, hoje = hoje, itens = itens, meta = 2000, aguaMl = 600, metaAguaMl = 2800, progresso = null,
            onDiaAnterior = {}, onProximoDia = {}, onEditarMeta = {}, onApagar = {}, onCamera = {}, onGaleria = {}, onBuscar = {},
        )
    }

    @Test fun diarioClaro() = captura(false) { Diario() }
    @Test fun diarioEscuro() = captura(true) { Diario() }
    @Test fun diarioVazio() = captura(false) { Diario(vazio = true) }
    @Test fun revisaoClaro() = captura(false) { Revisao_() }
    @Test fun revisaoEscuro() = captura(true) { Revisao_() }
    @Test fun revisaoCarregando() = captura(false) { Revisao_(carregando = true) }
    @Test fun buscaClaro() = captura(false) { Busca("feijao") }
    @Test fun buscaSugestoesEscuro() = captura(true) { Busca("") }

    @Composable
    private fun Assinatura(modo: ModoAssinatura) = TelaAssinatura(
        modo = modo, precos = Precos(), plano = Plano.ANUAL, processando = false, erro = null,
        onPlano = {}, onAssinar = {}, onRestaurar = {}, onGerenciar = {}, onFechar = {},
    )

    @Composable
    private fun DiarioCom(tipo: TipoAssinatura, expira: LocalDate? = null) = TelaDiario(
        dia = hoje, hoje = hoje, itens = itensDia.take(2), meta = 2000,
        onDiaAnterior = {}, onProximoDia = {}, onEditarMeta = {}, onApagar = {}, onCamera = {}, onGaleria = {}, onBuscar = {},
        assinatura = EstadoAssinatura(tipo, expira),
    )

    @Test fun assinaturaTesteGratis() = captura(false) { Assinatura(ModoAssinatura.TESTE_GRATIS) }
    @Test fun assinaturaAssinarEscuro() = captura(true) { Assinatura(ModoAssinatura.ASSINAR) }
    @Test fun assinaturaSuspensa() = captura(false) { Assinatura(ModoAssinatura.SUSPENSA) }
    @Test fun assinaturaPendente() = captura(false) { Assinatura(ModoAssinatura.PENDENTE) }
    @Test fun avisoTeste() = captura(false) { DiarioCom(TipoAssinatura.TESTE, hoje.plusDays(4)) }
    @Test fun avisoProblemaPagamento() = captura(false) { DiarioCom(TipoAssinatura.PROBLEMA_PAGAMENTO, hoje.plusDays(6)) }
    @Test fun avisoCanceladaEscuro() = captura(true) { DiarioCom(TipoAssinatura.CANCELADA, hoje.plusDays(15)) }
    @Test fun avisoInativa() = captura(false) { DiarioCom(TipoAssinatura.EXPIRADA) }

    private val semana by lazy {
        Exemplo.semana(taco, hoje).groupBy { it.data }.map { (data, itens) ->
            ResumoDia(
                data, itens.sumOf { it.kcal }, itens.sumOf { it.proteinaG }, itens.sumOf { it.carboidratoG },
                itens.sumOf { it.gorduraG }, itens.sumOf { it.fibraG }, itens.size, itens.map { it.refeicao }.distinct().size,
            )
        }.sortedByDescending { it.data }
    }

    @Test fun semanaDeExemploTemSeteDias() {
        val itens = Exemplo.semana(taco, hoje)
        org.junit.Assert.assertEquals(7, itens.map { it.data }.distinct().size)
        org.junit.Assert.assertTrue(itens.all { it.gramas > 0 && (it.kcal > 0 || it.tacoId == Extras.CREATINA) })
    }

    private val progressoExemplo by lazy {
        val linhas = Exemplo.semana(taco, hoje).groupBy { it.data to it.refeicao }.map { (k, itens) ->
            br.com.plateview.app.dados.LinhaRefeicao(k.first, k.second, itens.sumOf { it.kcal }, itens.sumOf { it.fibraG })
        }
        br.com.plateview.app.dados.Jogo.calcular(linhas, hoje, 2000, 2)
    }

    @Composable
    private fun Historico(vazio: Boolean = false) = TelaHistorico(
        dias = if (vazio) emptyList() else semana, meta = 2000, hoje = hoje, onAbrirDia = {},
        progresso = if (vazio) null else progressoExemplo,
    )

    @Composable
    private fun Conta(e: EstadoAssinatura) = TelaConta(
        assinatura = e, hoje = hoje, meta = 2000, versao = "0.1.0",
        onAcaoAssinatura = {}, onRestaurar = {}, onEditarMeta = {}, onAjudaPagamento = {}, onSuporte = {}, onDadosExemplo = {},
    )

    @Test fun historicoClaro() = captura(false) { Historico() }
    @Test fun historicoEscuro() = captura(true) { Historico() }
    @Test fun historicoVazio() = captura(false) { Historico(vazio = true) }
    @Test fun contaAtiva() = captura(false) { Conta(EstadoAssinatura(TipoAssinatura.ATIVA, hoje.plusDays(23), plano = "mensal")) }
    @Test fun contaAtivaEscuro() = captura(true) { Conta(EstadoAssinatura(TipoAssinatura.ATIVA, hoje.plusDays(300), plano = "anual")) }
    @Test fun contaTeste() = captura(false) { Conta(EstadoAssinatura(TipoAssinatura.TESTE, hoje.plusDays(4), plano = "mensal")) }
    @Test fun contaCancelada() = captura(false) { Conta(EstadoAssinatura(TipoAssinatura.CANCELADA, hoje.plusDays(15), plano = "anual")) }
    @Test fun contaPagamentoRecusado() = captura(false) { Conta(EstadoAssinatura(TipoAssinatura.PROBLEMA_PAGAMENTO, hoje.plusDays(6), plano = "mensal")) }
    @Test fun contaExpirada() = captura(false) { Conta(EstadoAssinatura(TipoAssinatura.EXPIRADA, hoje.minusDays(3), plano = "mensal")) }

    @Test fun metaPrimeiraVez() = captura(false) {
        TelaMeta(metaAtual = 2000, perfilSalvo = Perfil(Sexo.MASCULINO, 28, 82.0, 178, Treino.MODERADO), primeiraVez = true,
            onUsarPerfil = {}, onUsarManual = {}, onFechar = {})
    }
    @Test fun metaEscuro() = captura(true) {
        TelaMeta(metaAtual = 2400, perfilSalvo = Perfil(Sexo.FEMININO, 31, 63.5, 165, Treino.POUCO), onUsarPerfil = {}, onUsarManual = {}, onFechar = {})
    }

    @Test fun buscaProdutosDeMarca() = captura(false) {
        TelaBusca(
            texto = "lasanha sadia", onTexto = {}, resultados = emptyList(), onEscolher = {}, onFechar = {}, focarAoAbrir = false, taco = taco,
            externo = br.com.plateview.app.EstadoExterno(
                consulta = "lasanha sadia",
                produtos = listOf(
                    br.com.plateview.app.api.ProdutoExterno("Lasanha bolonhesa", "Sadia", "1", 146.0, 6.2, 17.5, 5.4, 1.1, 350.0, 300.0),
                    br.com.plateview.app.api.ProdutoExterno("Lasanha 4 queijos", "Sadia", "2", 171.0, 7.0, 18.0, 7.6, 0.9, 400.0, 300.0),
                ),
            ),
        )
    }

    @Test fun buscaComCombosEMaisUsados() = captura(false) {
        TelaBusca(
            texto = "", onTexto = {}, resultados = emptyList(), onEscolher = {}, onFechar = {}, focarAoAbrir = false, taco = taco,
            maisUsados = listOf(
                AlimentoFrequente(3, "Arroz branco", 9, 150.0),
                AlimentoFrequente(561, "Feijão carioca", 9, 120.0),
                AlimentoFrequente(410, "Peito de frango grelhado", 7, 120.0),
                AlimentoFrequente(182, "Banana prata", 6, 100.0),
                AlimentoFrequente(Extras.WHEY, "Whey protein", 5, 30.0),
            ),
            combos = Exemplo.combos().mapIndexed { i, c -> c.copy(id = i + 1L) },
        )
    }

    @Test fun infoNutricional() = captura(false) {
        TelaInfoNutricional(
            dia = hoje, hoje = hoje, itens = itensDia, taco = taco, metaKcal = 2000,
            perfil = Perfil(Sexo.MASCULINO, 28, 82.0, 178, Treino.MODERADO), onFechar = {},
        )
    }
    @Test fun infoNutricionalEscuro() = captura(true) {
        TelaInfoNutricional(dia = hoje, hoje = hoje, itens = itensDia, taco = taco, metaKcal = 2000, perfil = null, onFechar = {})
    }

    @Test fun parabensConquista() = captura(false) {
        TelaCelebracao(
            Celebracao("🏅", "Conquista desbloqueada!", "Semana perfeita", "7 dias seguidos registrando", Mensagens.conquista("seq7")),
            onContinuar = {},
        )
    }
    @Test fun parabensNivel() = captura(true) {
        TelaCelebracao(
            Celebracao("🌿", "Você subiu de nível!", "Nível 2 · Broto", "210 pontos", Mensagens.nivel(br.com.plateview.app.dados.Nivel.BROTO)),
            onContinuar = {},
        )
    }
}

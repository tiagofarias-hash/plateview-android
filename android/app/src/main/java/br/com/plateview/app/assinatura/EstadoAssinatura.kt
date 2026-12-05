package br.com.plateview.app.assinatura

import java.time.LocalDate

enum class TipoAssinatura {
    CARREGANDO,
    SEM_ASSINATURA,
    TESTE,
    ATIVA,
    CANCELADA, // renovação desligada; acesso até o fim do período
    PROBLEMA_PAGAMENTO, // cobrança falhou; acesso continua durante o prazo do Google
    SUSPENSA, // cobrança falhou e o prazo acabou; sem acesso até corrigir
    PAUSADA,
    PENDENTE, // ex.: boleto ainda não compensado
    EXPIRADA;

    companion object {
        fun doServidor(estado: String) = when (estado) {
            "teste" -> TESTE
            "ativa" -> ATIVA
            "cancelada" -> CANCELADA
            "problema_pagamento" -> PROBLEMA_PAGAMENTO
            "suspensa" -> SUSPENSA
            "pausada" -> PAUSADA
            "pendente" -> PENDENTE
            "expirada" -> EXPIRADA
            else -> SEM_ASSINATURA
        }
    }
}

data class EstadoAssinatura(
    val tipo: TipoAssinatura = TipoAssinatura.CARREGANDO,
    val expiraEm: LocalDate? = null,
    /** O Google Play oferece os 7 dias grátis para esta conta (só na primeira assinatura). */
    val testeDisponivel: Boolean = false,
    /** Plano base no Google Play: "mensal" ou "anual". */
    val plano: String? = null,
) {
    /** Enquanto carrega, liberamos: melhor não bloquear quem pagou por causa de internet lenta. */
    val temAcesso: Boolean
        get() = tipo in setOf(
            TipoAssinatura.CARREGANDO, TipoAssinatura.TESTE, TipoAssinatura.ATIVA,
            TipoAssinatura.CANCELADA, TipoAssinatura.PROBLEMA_PAGAMENTO,
        )
}

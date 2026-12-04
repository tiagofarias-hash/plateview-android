package br.com.plateview.app

import br.com.plateview.app.assinatura.EstadoAssinatura
import br.com.plateview.app.assinatura.TipoAssinatura
import br.com.plateview.app.ui.avisoAssinatura
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AssinaturaTest {
    private val hoje = LocalDate.of(2026, 12, 10)

    @Test
    fun acessoPorEstado() {
        val comAcesso = setOf(
            TipoAssinatura.CARREGANDO, TipoAssinatura.TESTE, TipoAssinatura.ATIVA,
            TipoAssinatura.CANCELADA, TipoAssinatura.PROBLEMA_PAGAMENTO,
        )
        TipoAssinatura.entries.forEach {
            assertEquals(it.name, it in comAcesso, EstadoAssinatura(it).temAcesso)
        }
    }

    @Test
    fun estadosDoServidor() {
        assertEquals(TipoAssinatura.PROBLEMA_PAGAMENTO, TipoAssinatura.doServidor("problema_pagamento"))
        assertEquals(TipoAssinatura.SUSPENSA, TipoAssinatura.doServidor("suspensa"))
        assertEquals(TipoAssinatura.SEM_ASSINATURA, TipoAssinatura.doServidor("qualquer"))
    }

    @Test
    fun avisos() {
        assertNull(avisoAssinatura(EstadoAssinatura(TipoAssinatura.ATIVA), hoje))
        assertEquals("Faltam 3 dias do período grátis", avisoAssinatura(EstadoAssinatura(TipoAssinatura.TESTE, hoje.plusDays(3)), hoje)!!.texto)
        assertEquals("Sua assinatura termina em 25/12", avisoAssinatura(EstadoAssinatura(TipoAssinatura.CANCELADA, LocalDate.of(2026, 12, 25)), hoje)!!.texto)
        val problema = avisoAssinatura(EstadoAssinatura(TipoAssinatura.PROBLEMA_PAGAMENTO, LocalDate.of(2026, 12, 15)), hoje)!!
        assertTrue(problema.texto.contains("15/12"))
        assertFalse(problema.abreTelaAssinatura)
        assertTrue(avisoAssinatura(EstadoAssinatura(TipoAssinatura.EXPIRADA), hoje)!!.abreTelaAssinatura)
    }
}

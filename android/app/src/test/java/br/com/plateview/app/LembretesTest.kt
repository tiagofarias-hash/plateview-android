package br.com.plateview.app

import br.com.plateview.app.lembretes.Lembretes
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

class LembretesTest {
    @Test
    fun agendaHojeSeAindaNaoPassouSenaoAmanha() {
        val manha = LocalDateTime.of(2026, 12, 1, 10, 0)
        assertEquals(Duration.ofHours(3), Lembretes.esperaAte(LocalTime.of(13, 0), manha))
        assertEquals(Duration.ofHours(23), Lembretes.esperaAte(LocalTime.of(9, 0), manha))
    }

    @Test
    fun textoParaCadaRefeicao() {
        Lembretes.HORARIOS.forEach { (refeicao, _) -> assert(Lembretes.textoDo(refeicao) != "Registre sua refeição.") }
    }
}

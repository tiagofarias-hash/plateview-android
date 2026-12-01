package br.app.pratocerto.dados

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Arquivo de backup: diário, combos, meta e perfil. Não leva a assinatura (essa fica com o Google Play). */
@Serializable
data class ArquivoBackup(
    val app: String = "PratoCerto",
    val versao: Int = 1,
    val geradoEm: String = "",
    val metaKcal: Int? = null,
    val perfil: PerfilBackup? = null,
    val itens: List<ItemDiario> = emptyList(),
    val combos: List<Combo> = emptyList(),
    val agua: List<AguaRegistro> = emptyList(),
    /** Alimentos de marca/rótulo/cadastrados; os ids precisam voltar iguais para o diário e os combos continuarem apontando certo. */
    val proprios: List<AlimentoProprio> = emptyList(),
) {
    companion object {
        private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

        fun deTexto(texto: String): ArquivoBackup {
            val b = json.decodeFromString<ArquivoBackup>(texto)
            require(b.app == "PratoCerto") { "Este arquivo não é um backup do PratoCerto." }
            require(b.versao <= 1) { "Este backup é de uma versão mais nova do app. Atualize o PratoCerto." }
            return b
        }
    }

    fun paraTexto(): String = json.encodeToString(serializer(), this)
}

@Serializable
data class PerfilBackup(
    val sexo: String,
    val idade: Int,
    val pesoKg: Double,
    val alturaCm: Int,
    val treino: String,
    val objetivo: String,
) {
    fun paraPerfil() = Perfil(
        sexo = runCatching { Sexo.valueOf(sexo) }.getOrDefault(Sexo.MASCULINO),
        idade = idade, pesoKg = pesoKg, alturaCm = alturaCm,
        treino = runCatching { Treino.valueOf(treino) }.getOrDefault(Treino.POUCO),
        objetivo = runCatching { Objetivo.valueOf(objetivo) }.getOrDefault(Objetivo.MANTER),
    )

    companion object {
        fun de(p: Perfil) = PerfilBackup(p.sexo.name, p.idade, p.pesoKg, p.alturaCm, p.treino.name, p.objetivo.name)
    }
}

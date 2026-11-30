# PratoCerto (nome provisório)

App Android que estima calorias e nutrientes a partir da foto da refeição. Sem anúncios.

- **app Android** (`android/`): Kotlin + Jetpack Compose. Foto ou galeria → lista de alimentos editável → calorias e macros → diário do dia com meta.
- **servidor** (`backend/`): Cloudflare Worker. Recebe a foto, pede ao Claude Haiku 5.5 para identificar os alimentos e estimar as porções, e tem uma trava anti-abuso de 100 fotos por dia (uso normal não tem limite).
- **tabela nutricional** (`data/taco.json`): TACO 4ª edição (NEPA/UNICAMP), 597 alimentos, valores por 100 g. A IA só identifica o alimento e a porção; os nutrientes vêm sempre da tabela.

## Como a análise funciona

1. O app reduz a foto para 1024 px e envia ao servidor com o comprovante da assinatura do Google Play.
2. O servidor confere no Google Play se a assinatura dá acesso e aplica a trava anti-abuso (no fuso de Brasília).
3. O Claude recebe a foto e a lista de alimentos da TACO, e devolve `taco_id` + gramas de cada item.
4. O app calcula os nutrientes pela TACO e mostra tudo para o usuário corrigir antes de salvar.

Custo estimado: menos de R$0,01 por foto.

## Rodar o servidor

```bash
cd backend
npm install
npm test
npx wrangler kv namespace create USO      # copie o id para wrangler.toml
npx wrangler secret put ANTHROPIC_API_KEY
npx wrangler secret put PLAY_CONTA_SERVICO   # JSON da conta de serviço (ver abaixo)
npx wrangler deploy
```

## Rodar o app

Abra a pasta `android/` no Android Studio. Crie `android/local.properties` com:

```
API_URL=https://pratocerto-api.SEU-USUARIO.workers.dev
```

No build de teste (debug), se o produto ainda não existir no Play Console, o app libera tudo para dar para testar.

## Assinatura (Google Play)

Não há login no app: a conta Google da Play Store identifica o assinante.

1. **Play Console → Monetizar → Assinaturas**: crie o produto `pratocerto_premium` com dois planos básicos, `mensal` (R$ 7,90, renovação mensal) e `anual` (R$ 69,90, renovação anual). Em cada plano, crie a oferta `teste-7-dias` (fase grátis de 7 dias, elegibilidade "novos clientes").
2. **Período de carência** (recomendado): 7 dias, e "conta em espera" ligada. É o prazo em que o Google tenta cobrar de novo quando o cartão falha.
3. **Conta de serviço**: no Google Cloud, crie uma conta de serviço e uma chave JSON; no Play Console → Usuários e permissões, convide o e-mail dela com a permissão "Ver dados financeiros". Cole o JSON no segredo `PLAY_CONTA_SERVICO` do servidor.

| Situação no Google Play | O que o usuário vê | Pode registrar refeições? |
|---|---|---|
| Nunca assinou | Tela com 7 dias grátis (na 1ª abertura e ao tentar registrar) | Não |
| Teste grátis | Aviso "Faltam N dias do período grátis" | Sim |
| Ativa | Nada | Sim |
| Cancelada (até o fim do período) | Aviso "Sua assinatura termina em dd/MM" + Reativar | Sim |
| Cobrança falhou (carência) | Aviso laranja "Atualize até dd/MM" + Atualizar pagamento | Sim |
| Suspensa (carência acabou) | Tela "Não conseguimos cobrar" + Atualizar pagamento | Não |
| Pausada | Tela "Assinatura pausada" + Retomar | Não |
| Pagamento pendente (boleto) | Tela "Pagamento em processamento" | Não |
| Expirada | Aviso "Assinatura inativa" + tela para assinar | Não |

O histórico de refeições continua visível em todos os casos.

O GitHub Actions roda os testes e gera um APK de teste a cada pull request (aba Actions → artefato `pratocerto-debug-apk`).

## Próximos passos

- Testar a assinatura com contas de teste do Play Console (faixa de teste interno).
- Ícone, nome definitivo e ID do pacote antes de publicar.
- Testar a precisão com fotos reais de pratos brasileiros.

## Créditos

Tabela Brasileira de Composição de Alimentos – TACO, 4ª edição revisada e ampliada. NEPA/UNICAMP, Campinas, 2011. Conversão para JSON: github.com/marcelosanto/tabela_taco (MIT).
- Fonte Plus Jakarta Sans (SIL Open Font License 1.1), via Google Fonts.

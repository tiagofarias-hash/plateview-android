# PratoCerto (nome provisório)

App Android que estima calorias e nutrientes a partir da foto da refeição. Sem anúncios.

- **app Android** (`android/`): Kotlin + Jetpack Compose. Foto ou galeria → lista de alimentos editável → calorias e macros → diário do dia com meta.
- **servidor** (`backend/`): Cloudflare Worker. Recebe a foto, pede ao Claude Haiku 5.5 para identificar os alimentos e estimar as porções, e tem uma trava anti-abuso de 100 fotos por dia (uso normal não tem limite).
- **tabela nutricional** (`data/taco.json`): TACO 4ª edição (NEPA/UNICAMP), 597 alimentos, valores por 100 g. A IA só identifica o alimento e a porção; os nutrientes vêm sempre da tabela.

## Como a análise funciona

1. O app reduz a foto para 1024 px e envia ao servidor com o token do login Google.
2. O servidor confere o login e a trava anti-abuso (no fuso de Brasília).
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
npx wrangler deploy
```

Em `wrangler.toml`, preencha `GOOGLE_CLIENT_ID` com o ID do cliente OAuth **Web** criado no Google Cloud Console.

## Rodar o app

Abra a pasta `android/` no Android Studio. Crie `android/local.properties` com:

```
API_URL=https://pratocerto-api.SEU-USUARIO.workers.dev
GOOGLE_CLIENT_ID=o-mesmo-id-web.apps.googleusercontent.com
```

No Google Cloud Console também é preciso criar um cliente OAuth **Android** com o nome do pacote (`br.app.pratocerto`) e o SHA-1 da chave de assinatura, para o login com Google funcionar.

O GitHub Actions roda os testes e gera um APK de teste a cada pull request (aba Actions → artefato `pratocerto-debug-apk`).

## Próximos passos

- Assinatura pelo Google Play Billing: 7 dias grátis, depois R$7,90/mês ou R$69,90/ano, com verificação no servidor.
- Ícone, nome definitivo e ID do pacote antes de publicar.
- Testar a precisão com fotos reais de pratos brasileiros.

## Créditos

Tabela Brasileira de Composição de Alimentos – TACO, 4ª edição revisada e ampliada. NEPA/UNICAMP, Campinas, 2011. Conversão para JSON: github.com/marcelosanto/tabela_taco (MIT).
- Fonte Plus Jakarta Sans (SIL Open Font License 1.1), via Google Fonts.

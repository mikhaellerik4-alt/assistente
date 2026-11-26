# Assistente pessoal por voz (Android + Claude na nuvem) — visão geral

Para instalar e publicar, siga o arquivo INSTRUCOES.md.

## Fluxo
Palavra de ativação (Porcupine) -> modo conversa: ouve (SpeechRecognizer pt-BR) -> envia ao Claude com ferramentas -> executa no celular -> responde por voz (TTS) -> volta a ouvir. Encerra após 2 silêncios ou ao dizer "obrigado/tchau".

## Ferramentas que o Claude pode acionar
| Ferramenta | O que faz | Como |
|---|---|---|
| calcular | contas | avaliador local |
| compras_* | lista de compras | armazenamento local |
| criar_lembrete | lembrete automático | AlarmManager + notificação |
| criar_compromisso | grava na agenda | CalendarContract |
| enviar_mensagem | WhatsApp, Instagram, outros | prepara a mensagem; o usuário toca na notificação para enviar |
| web_search | pesquisa | busca do próprio Claude (roda no servidor da Anthropic) |

## Limites importantes
- WhatsApp/Instagram não têm API oficial para contas pessoais. Enviar sozinho exigiria Acessibilidade (burla o app, risco de banimento). Aqui a mensagem fica pronta e o usuário confirma com um toque. WhatsApp: contato buscado na agenda (assume DDI 55). Instagram: abre o compartilhamento do app, sem escolher o destinatário.
- Android 10+ bloqueia abrir telas a partir de serviço em segundo plano; por isso a mensagem vira notificação tocável.
- Microfone em segundo plano exige serviço em primeiro plano com notificação fixa.
- Chaves (Claude e Picovoice) são digitadas no app e ficam só no aparelho; nada é embutido no APK nem no repositório.
- Atualização OTA: o app consulta a última Release do GitHub (repositório público), baixa o APK e abre o instalador do Android; o usuário confirma a instalação. A atualização só funciona se o APK for assinado com a mesma chave (keystore) de sempre.

Este código é um ponto de partida: não foi compilado nem testado. Ajuste versões e imports conforme o Android Studio ou o log do GitHub Actions indicarem.

## Próximos passos
Trocar SpeechRecognizer por Whisper, Room para a lista, lembretes recorrentes, tela de configurações melhor, aviso de nova versão por notificação.

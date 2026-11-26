# Como montar, gerar o APK no GitHub e atualizar pelo próprio app

> **Versão 1.0.1.** O passo a passo de uso também está dentro do app: botão **📖 Como configurar** (abre sozinho na primeira vez).
>
> Novidades: não trava mais no Android 14 quando o sistema fecha o serviço; mensagens de erro faladas (chave inválida, sem crédito, sem internet); a conversa não fica muda quando o Claude só usa ferramentas; datas com ou sem fuso; lembretes sobrevivem ao reinício do celular; o app pede todas as permissões que faltam; a notificação fixa é silenciosa; botões **Parar assistente** e **Liberar bateria**; quadro de status completo; "Salvar e iniciar" recarrega chaves e arquivos novos.

Tempo estimado: 40 a 60 minutos na primeira vez. Você precisa de um computador e de um celular Android (10 ou superior).

## O que você vai ter no final
- Um repositório seu no GitHub que gera o APK sozinho (GitHub Actions) toda vez que você publicar uma versão.
- O app instalado no celular, com botão "Buscar e instalar atualização" que baixa a versão nova direto do GitHub.

---

## Parte 1 — Contas e chaves (uma vez só)

**1. GitHub:** crie uma conta grátis em github.com.

**2. Claude (Anthropic):** em console.anthropic.com crie uma conta, adicione crédito (o uso é cobrado por consumo) e gere uma chave em "API Keys". Guarde-a (começa com `sk-ant-`).

**3. Picovoice (palavra de ativação):**
1. Crie conta grátis em console.picovoice.ai e copie sua **AccessKey**.
2. Em **Porcupine**, escolha o idioma **Portuguese**, digite a frase (ex.: "ei assistente"), plataforma **Android**, e baixe o arquivo **.ppn**.
3. Baixe também o modelo de português **porcupine_params_pt.pv** no repositório github.com/Picovoice/porcupine, pasta `lib/common`.
4. Mande os dois arquivos (.ppn e .pv) para o celular (e-mail, Drive, cabo).

> O .ppn e a AccessKey são pessoais. Cada pessoa que usar o app gera os seus.

---

## Parte 2 — Criar o repositório

1. No GitHub: **New repository**. Nome livre (ex.: `assistente`). Marque **Public** (obrigatório: o app consulta as versões sem login).
2. Extraia o ZIP no computador e envie **todo o conteúdo da pasta** para o repositório, mantendo a estrutura. Duas formas:
   - **Pelo git:** `git init && git add . && git commit -m "primeira versão" && git branch -M main && git remote add origin URL_DO_REPO && git push -u origin main`
   - **Pelo site:** "Add file > Upload files" e arraste as pastas. Se a pasta oculta `.github` não subir, use "Add file > Create new file", digite o caminho `.github/workflows/release.yml` e cole o conteúdo do arquivo.
3. Confirme que no repositório existem `app/`, `.github/workflows/release.yml`, `settings.gradle.kts` etc. na raiz.

Não coloque chaves de API no repositório. Elas são digitadas no app.

---

## Parte 3 — Chave de assinatura do APK

> **Atalho:** se você recebeu os arquivos `release.jks` e `SEGREDOS-GITHUB.txt` junto com este ZIP, a chave já está pronta. Pule para o passo 3 abaixo e copie os 4 valores do `SEGREDOS-GITHUB.txt`. Dá para fazer tudo pelo navegador do celular.

O Android só aceita atualizar um app se o novo APK for assinado com **a mesma chave** do anterior. Crie uma chave e guarde-a para sempre (se perder, será preciso desinstalar o app e reinstalar).

1. Instale o Java 17 (se não tiver) e rode no terminal:
   ```
   keytool -genkeypair -v -keystore release.jks -alias assistente -keyalg RSA -keysize 2048 -validity 10000
   ```
   Escolha uma senha e anote-a. Responda o resto como quiser.
2. Converta o arquivo em texto (base64):
   - Linux: `base64 -w0 release.jks`
   - Mac: `base64 -i release.jks`
   - Windows (PowerShell): `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release.jks"))`
3. No repositório: **Settings > Secrets and variables > Actions > New repository secret**. Crie 4 segredos:

| Nome | Valor |
|---|---|
| `KEYSTORE_BASE64` | o texto gerado no passo 2 |
| `KEYSTORE_PASSWORD` | a senha da keystore |
| `KEY_ALIAS` | `assistente` |
| `KEY_PASSWORD` | a senha da chave (a mesma, se você usou uma só) |

4. Guarde o `release.jks` em local seguro (backup). **Nunca** o envie ao repositório.

---

## Parte 4 — Gerar o APK (publicar uma versão)

1. No repositório: **Releases > Create a new release**.
2. Em "Choose a tag" digite `v1.0.0` e clique em "Create new tag". Publique (**Publish release**).
   - Alternativa pelo terminal: `git tag v1.0.0 && git push origin v1.0.0`
3. Abra a aba **Actions**: um fluxo "Gerar APK e publicar release" começa. Leva uns 5 a 10 minutos.
4. Quando ficar verde, a Release `v1.0.0` terá o arquivo `assistente-v1.0.0.apk` anexado.
5. Se ficar vermelho, abra o log, veja o erro e corrija (os mais comuns estão no fim deste arquivo).

---

## Parte 5 — Instalar no celular

1. No celular, abra a página da Release no navegador e baixe o `.apk`.
2. Ao abrir, o Android vai pedir para permitir "instalar apps desconhecidos" para o navegador: permita e instale.
3. Abra o **Assistente** e preencha:
   - Chave do Claude e AccessKey do Picovoice;
   - **Escolher palavra de ativação (.ppn)** e **Escolher modelo de idioma (.pv)**.
4. Toque em **Salvar e iniciar** e aceite as permissões (microfone, notificações, contatos, agenda). Se pedir, permita **alarmes e lembretes**.
5. Recomendado: nas configurações do Android, desative a otimização de bateria para este app, para o microfone continuar ativo em segundo plano.
6. Diga a palavra de ativação e converse. Exemplo: "Anota leite e pão na lista de compras" ou "Me lembra amanhã às 9h de ligar para o dentista".

---

## Parte 6 — Atualizar (OTA)

1. Faça a alteração no código (ou só quer uma versão nova) e publique uma nova Release com número **maior**: `v1.0.1`, `v1.1.0`...
2. Aguarde o fluxo da aba Actions ficar verde.
3. No celular, abra o app: ele avisa "Nova versão disponível". Toque em **Buscar e instalar atualização**.
4. Na primeira vez o Android pede para permitir instalar apps deste aplicativo; permita, volte e toque de novo.
5. Confirme a instalação na tela do Android. Suas chaves e arquivos continuam salvos.

Observações:
- O número da versão vem da tag (`v1.0.1` vira versão 1.0.1). Sempre use um número maior que o anterior.
- O Android exige que você confirme a instalação; atualização totalmente silenciosa não é permitida para apps comuns.
- O app só enxerga a **última** Release publicada (não conta rascunhos nem pré-lançamentos).

---

## Problemas comuns

| Sintoma | Causa provável |
|---|---|
| Actions falha em "Restaurar keystore" | segredo `KEYSTORE_BASE64` vazio ou com quebra de linha; gere de novo |
| "Keystore was tampered with" | `KEYSTORE_PASSWORD` errada |
| Erro de compilação em Kotlin/Gradle | versão de biblioteca; leia o log e ajuste `app/build.gradle.kts` |
| "App não instalado" ao atualizar | APK assinado com outra chave; desinstale e instale de novo (perde configurações) |
| App diz "GitHub respondeu 404" | repositório privado, ou ainda sem nenhuma Release |
| Notificação "Configuração incompleta" | falta chave ou arquivo .ppn/.pv no app |
| Erro na palavra de ativação | .ppn não é de Android, idioma diferente do .pv, ou AccessKey inválida |
| Assistente para de ouvir | otimização de bateria do Android; desative para o app |

## Segurança e custos
- As chaves ficam só no armazenamento privado do app, no aparelho de cada pessoa. Quem usar o app paga o próprio uso do Claude.
- O código é público, mas não contém segredos. Os segredos de assinatura ficam apenas nos "Secrets" do GitHub.
- Defina um limite de gasto mensal no console da Anthropic.

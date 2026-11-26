package com.exemplo.assistente

import android.os.Bundle
import android.text.Html
import android.text.method.LinkMovementMethod
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity

/** Passo a passo de configuração, dentro do próprio app. */
class HelpActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        val pad = (16 * d).toInt()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad)
        }
        col.addView(TextView(this).apply {
            text = Html.fromHtml(TEXTO, Html.FROM_HTML_MODE_COMPACT)
            textSize = 15f
            setLineSpacing(0f, 1.15f)
            movementMethod = LinkMovementMethod.getInstance()
        })
        col.addView(Button(this).apply {
            text = "Entendi, voltar para a configuração"; isAllCaps = false
            setOnClickListener { finish() }
        })
        setContentView(ScrollView(this).apply { addView(col) })
        title = "Como configurar"
    }

    companion object {
        private val TEXTO = """
<h2>Como fazer o Assistente funcionar</h2>
<p>São 4 etapas. Leva uns 15 minutos na primeira vez. Depois disso, é só falar.</p>

<h3>1. Chave do Claude (o cérebro)</h3>
<p>1. Abra <a href="https://console.anthropic.com">console.anthropic.com</a> e crie uma conta.<br>
2. Em <b>Billing</b>, adicione crédito (cobra por uso; uma conversa curta custa centavos).<br>
3. Em <b>API Keys</b>, toque em <b>Create Key</b> e copie a chave (começa com <tt>sk-ant-</tt>).<br>
4. Cole no campo <b>Chave da API do Claude</b>.<br>
<i>Dica: em Limits, defina um limite de gasto mensal.</i></p>

<h3>2. Picovoice (a palavra de ativação)</h3>
<p>1. Abra <a href="https://console.picovoice.ai">console.picovoice.ai</a> e crie uma conta grátis.<br>
2. Na página inicial, copie a <b>AccessKey</b> e cole no campo <b>Chave do Picovoice</b>.<br>
3. Vá em <b>Porcupine</b>: idioma <b>Portuguese</b>, digite a frase (ex.: <i>"ei assistente"</i>), plataforma <b>Android</b>, e baixe o arquivo <b>.ppn</b> (vem num .zip: extraia).<br>
4. Baixe o modelo de português <b>porcupine_params_pt.pv</b>:
<a href="https://github.com/Picovoice/porcupine/tree/master/lib/common">github.com/Picovoice/porcupine › lib/common</a> (abra o arquivo e toque em <b>Download raw</b>).<br>
5. No app, toque em <b>Escolher palavra de ativação (.ppn)</b> e depois em <b>Escolher modelo de idioma (.pv)</b>, e selecione os arquivos na pasta Downloads.</p>
<p><i>O .ppn e o .pv precisam ser do mesmo idioma (Portuguese) e o .ppn precisa ser da plataforma Android.</i></p>

<h3>3. Ligar o assistente</h3>
<p>1. Toque em <b>▶ Salvar e iniciar</b>.<br>
2. Aceite as permissões: <b>microfone</b>, <b>notificações</b>, <b>contatos</b> e <b>agenda</b>.<br>
3. Se abrir a tela <b>Alarmes e lembretes</b>, ative para o Assistente e volte.<br>
4. Toque em <b>Liberar bateria</b> e marque o Assistente como <b>Sem restrições</b>. Sem isso, o Android desliga o microfone depois de um tempo.<br>
5. Confira o quadro de status: tudo deve estar ✅ e o assistente 🟢 ligado.<br>
Uma notificação fixa “Assistente ouvindo a palavra de ativação” mostra que ele está ativo.</p>

<h3>4. Usar</h3>
<p>Diga a palavra de ativação. Ele responde <i>“Pois não?”</i>. Então fale normalmente:</p>
<p>• “Anota leite e pão na lista de compras”<br>
• “O que tem na minha lista de compras?”<br>
• “Me lembra amanhã às 9h de ligar para o dentista”<br>
• “Marca reunião sexta às 14h no escritório”<br>
• “Quanto é 15% de 380?”<br>
• “Manda no WhatsApp para a Maria: chego em 10 minutos”<br>
• “Pesquisa a previsão do tempo para Goiânia amanhã”</p>
<p>Ele continua ouvindo depois de cada resposta. Para encerrar, diga <i>“obrigado”</i> ou <i>“tchau”</i>, ou fique em silêncio duas vezes.</p>
<p><b>Mensagens:</b> por segurança, ele só <b>prepara</b> a mensagem. Toque na notificação “Mensagem pronta” para abrir o WhatsApp/Instagram e enviar.</p>

<h3>Depois de reiniciar o celular</h3>
<p>O Android não deixa o microfone ligar sozinho. Toque na notificação <b>“Assistente desligado”</b> (ou abra o app) e toque em <b>▶ Salvar e iniciar</b>. Os lembretes são mantidos.</p>

<h3>Atualizar o app</h3>
<p>Quando houver versão nova, aparece “Nova versão disponível”. Toque em <b>Buscar e instalar atualização</b>. Na primeira vez, permita “instalar apps desta fonte”, volte e toque de novo. Depois de atualizar, toque em <b>▶ Salvar e iniciar</b>. Suas chaves continuam salvas.</p>

<h3>Se algo der errado</h3>
<p>• <b>“Configuração incompleta”</b>: falta chave ou arquivo; veja o quadro de status.<br>
• <b>“Erro na palavra de ativação”</b>: AccessKey errada, .ppn não é de Android, ou idiomas diferentes entre .ppn e .pv.<br>
• <b>“A chave do Claude está inválida”</b>: copie a chave de novo, sem espaços.<br>
• <b>“Sua conta do Claude está sem crédito”</b>: adicione crédito no console da Anthropic.<br>
• <b>“Estou sem conexão”</b>: verifique Wi-Fi/dados.<br>
• <b>Para de ouvir depois de um tempo</b>: libere a bateria (etapa 3.4). Em Xiaomi/Samsung, ative também “Início automático”.<br>
• <b>Não reconhece o que eu falo</b>: instale/atualize o app Google e o pacote de voz Português (Brasil) em Configurações › Idioma › Reconhecimento de voz.<br>
• <b>Lembrete não toca</b>: ative “Alarmes e lembretes” para o Assistente.<br>
• <b>WhatsApp: “não encontrei o número”</b>: diga o nome como está salvo nos contatos.</p>

<h3>Privacidade e custos</h3>
<p>As chaves ficam só neste celular. Antes da palavra de ativação, nada do que você fala sai do aparelho. Depois dela, sua fala é transcrita pelo reconhecimento de voz do Android e o texto é enviado ao Claude. O uso do Claude é cobrado na sua conta da Anthropic.</p>
"""
    }
}

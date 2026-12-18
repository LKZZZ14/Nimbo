# Nimbo ☁️

**Backup automático de fotos e vídeos do Android no seu próprio Telegram.**

O Nimbo não é uma galeria: ele guarda suas fotos e vídeos num chat privado seu no Telegram, usando um bot criado por você, e mostra o que já está protegido. Sem servidor de terceiros, sem conta, sem mensalidade: os arquivos ficam no seu Telegram e o app só guarda no aparelho a lista do que já foi enviado.

## O que ele faz

- **Backup automático:** as fotos e vídeos novos são enviados em segundo plano (com opção de só Wi‑Fi). Também há o botão "Fazer backup agora" quando sobra algo pendente.
- **Aba Fotos:** as fotos e vídeos do aparelho, por dia, para você escolher o que enviar (toque longo para selecionar; abrindo uma foto há o botão "Fazer backup"). Um ícone de nuvem marca o que já está protegido.
- **Aba Nuvem:** só o que já tem backup, agrupado por dia (Hoje, Ontem…). Gesto de pinça nas duas grades para aumentar ou diminuir as miniaturas.
- **Salvar no aparelho:** baixa de volta (arquivos de até 20 MB, limite do bot do Telegram; vídeos maiores abrem no próprio Telegram).
- **Remover da nuvem:** apaga a foto do Telegram e do app, com confirmação. A cópia do aparelho não é mexida e não é enviada de novo.
- **Pastas do backup:** em Ajustes, escolha quais pastas entram (câmera, downloads, etc.). Por padrão, todas.
- **Vídeos grandes sem confusão:** vídeo acima de 50 MB (limite do Telegram) é compactado sozinho para caber. Só a cópia do backup é compactada; o original continua no aparelho.
- **Visual:** inspirado no app Prisma, com cantos cortados, fontes Space Grotesk e Inter, e temas Sistema, Claro, Escuro e Preto.
- **Idiomas:** português (padrão) e inglês.

## Instalação

1. Abra a aba **Releases** deste repositório e baixe o arquivo `app-release.apk` da versão mais recente.
2. Abra o arquivo no celular. Se o Android pedir, permita "instalar apps desconhecidos" para o navegador ou gerenciador de arquivos que você usou.
3. Requisito: Android 11 ou mais novo.
4. Na primeira abertura, permita o acesso às fotos e vídeos (e às notificações, para acompanhar o envio).

## Como conectar ao Telegram (passo a passo)

Você precisa de três coisas: um **bot**, um **chat** onde ele possa postar e o **token** do bot. Leva uns 3 minutos.

### 1. Criar o bot

1. No Telegram, procure por **@BotFather** (o oficial, com selo azul) e abra a conversa.
2. Envie `/newbot`.
3. Escolha um **nome** (pode ser qualquer um, ex.: "Meu Nimbo") e um **usuário**, que precisa terminar em `bot` (ex.: `meu_nimbo_bot`).
4. O BotFather responde com o **token**, parecido com `123456789:AAH...`. Copie e guarde com cuidado.

### 2. Escolher onde os backups vão ficar

**Opção A: grupo privado (recomendada, deixa tudo organizado)**

1. No Telegram, crie um **novo grupo** só para você (pode ser com você sozinho: ao criar, o Telegram pede ao menos um contato, e você pode removê-lo depois).
2. Adicione o seu bot ao grupo (procure pelo usuário dele).
3. Torne o bot **administrador** do grupo, com permissão de **apagar mensagens**. Sem isso o Telegram pode se recusar a apagar mensagens antigas ao usar "Remover da nuvem".
4. Envie no grupo a mensagem `/start@meu_nimbo_bot` (troque pelo usuário do seu bot). Isso faz o bot "enxergar" o grupo.

**Opção B: conversa direta com o bot**

1. Abra o seu bot e toque em **Iniciar** (ou envie `/start`).

### 3. Configurar no Nimbo

1. Abra o Nimbo e vá na aba **Ajustes**.
2. Cole o **token** no campo "Token do bot".
3. Toque em **Detectar chat**. O app mostra o chat encontrado; toque nele para preencher o **ID do chat**. (Em grupos, o ID é um número negativo, como `-1001234567890`.)
4. Toque em **Salvar e testar**. Se tudo deu certo, o bot manda uma mensagem de teste no chat e o app confirma.
5. Pronto. Ligue o **Backup automático** em Ajustes, toque em **Fazer backup agora** ou escolha fotos na aba **Fotos**.

> Se "Detectar chat" não achar nada: confirme que o bot está no grupo, envie de novo `/start@seubot` no grupo e tente outra vez. O Telegram só entrega ao app as mensagens das últimas 24 horas.

## Limites do Telegram

- O bot envia até **50 MB por arquivo**. Fotos e vídeos menores vão em qualidade original; vídeos maiores são compactados automaticamente. Vídeos muito longos (mais de uns 15 minutos) acima desse limite podem ficar de fora.
- O bot só **baixa** arquivos de até 20 MB. Para ver um vídeo maior, o app abre o chat no Telegram.
- Em grupos, o envio vai a cerca de 20 arquivos por minuto, então backups grandes demoram. O app respeita esse limite sozinho.
- A lista do que está na nuvem fica guardada no aparelho (o Telegram não deixa o bot ler o histórico antigo). Se você desinstalar o app, essa lista se perde, mas os arquivos continuam no seu chat.

## Privacidade e segurança

- O token fica guardado só no seu aparelho. **Não compartilhe o token**: quem tiver ele controla o bot. Se vazar, vá no @BotFather, envie `/revoke` e gere outro.
- Os arquivos ficam nos servidores do Telegram. Chats com bots não usam criptografia de ponta a ponta; mantenha o chat privado e só com você.
- O app não tem anúncios nem análises e só fala com o Telegram.

## Compilar

O projeto é Kotlin + Jetpack Compose (Material 3), com Room, WorkManager, OkHttp e Coil. O workflow em `.github/workflows/build.yml` compila o APK no GitHub Actions a cada push e o publica em Releases.

## Créditos

- Criado por **LKZZZ14**, desenvolvido com o **Claude** (Anthropic).
- Inspiração visual: a organização de galeria do **Google Fotos** (linha do tempo por dia) e o visual do app **Prisma** e o app **[CloudGallery](https://github.com/AKS-Labs/CloudGallery)**, de AKS-Labs, que usa o mesmo conceito de backup via Telegram. O Nimbo foi escrito do zero, sem copiar código desses projetos.
- O Nimbo não é afiliado ao Google nem ao Telegram. Google Fotos e Telegram são marcas dos seus respectivos donos.

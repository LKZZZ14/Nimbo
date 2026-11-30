# Nimbo ☁️

**Galeria para Android com backup de fotos e vídeos no seu próprio Telegram.**

O Nimbo mostra as fotos e vídeos do aparelho e envia tudo, em qualidade original, para um chat privado seu no Telegram, usando um bot criado por você. Sem servidor de terceiros, sem conta, sem mensalidade: os arquivos ficam no seu Telegram e o app só guarda no aparelho a lista do que já foi enviado.

## O que ele faz

- **Fotos:** galeria do aparelho agrupada por dia (Hoje, Ontem…), com seleção por toque longo e gesto de pinça para aumentar ou diminuir as miniaturas.
- **Álbuns:** as pastas do aparelho, com capa e quantidade de itens.
- **Nuvem:** tudo que já foi enviado, com miniatura. Dá para abrir, salvar de volta no aparelho ou mandar para a lixeira.
- **Lixeira:** restaurar ou excluir definitivamente (apaga também a mensagem no Telegram). Os itens saem sozinhos depois de 30 dias.
- **Backup manual e automático:** envie itens selecionados, "tudo que falta" ou deixe o backup automático mandar as fotos novas em segundo plano (com opção de só Wi‑Fi).
- **Vídeos grandes:** arquivos acima de 19 MB são enviados em partes e remontados ao restaurar. Limite de 4 GB por arquivo.
- **Compactar vídeos (opcional):** reduz vídeos acima de 10 MB antes do envio (1080p, 720p ou 480p). O original no aparelho não é alterado.
- **Material You:** usa as cores do seu papel de parede no Android 12 ou mais novo, com tema claro (branco gelo) e escuro (preto neutro) como alternativa.
- **Idiomas:** português (padrão) e inglês.

## Instalação

1. Abra a aba **Releases** deste repositório e baixe o arquivo `app-release.apk` da versão mais recente.
2. Abra o arquivo no celular. Se o Android pedir, permita "instalar apps desconhecidos" para o navegador ou gerenciador de arquivos que você usou.
3. Requisitos: Android 11 ou mais novo (as cores dinâmicas do Material You exigem Android 12+).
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
3. Envie no grupo a mensagem `/start@meu_nimbo_bot` (troque pelo usuário do seu bot). Isso faz o bot "enxergar" o grupo.

**Opção B: conversa direta com o bot**

1. Abra o seu bot e toque em **Iniciar** (ou envie `/start`).

### 3. Configurar no Nimbo

1. Abra o Nimbo e vá na aba **Ajustes**.
2. Cole o **token** no campo "Token do bot".
3. Toque em **Detectar chat**. O app mostra o chat encontrado; toque nele para preencher o **ID do chat**. (Em grupos, o ID é um número negativo, como `-1001234567890`.)
4. Toque em **Salvar e testar**. Se tudo deu certo, o bot manda uma mensagem de teste no chat e o app confirma.
5. Pronto. Volte para **Fotos**, selecione itens (toque longo) e envie, ou ligue o **Backup automático** em Ajustes.

> Se "Detectar chat" não achar nada: confirme que o bot está no grupo, envie de novo `/start@seubot` no grupo e tente outra vez. O Telegram só entrega ao app as mensagens das últimas 24 horas.

## Limites do Telegram

- Em grupos, o envio vai a cerca de 20 arquivos por minuto, então backups grandes demoram. O app respeita esse limite sozinho.
- Os arquivos vão como documento, em qualidade original. Vídeos divididos em partes aparecem no chat como `nome.mp4.part001`, `.part002`… e só rodam inteiros pelo app (Nuvem → Salvar no aparelho).
- A lista do que está na nuvem fica guardada no aparelho (o Telegram não deixa o bot ler o histórico antigo). Se você desinstalar o app, essa lista se perde, mas os arquivos continuam no seu chat.

## Privacidade e segurança

- O token fica guardado só no seu aparelho. **Não compartilhe o token**: quem tiver ele controla o bot. Se vazar, vá no @BotFather, envie `/revoke` e gere outro.
- Os arquivos ficam nos servidores do Telegram. Chats com bots não usam criptografia de ponta a ponta; mantenha o chat privado e só com você.
- O app não tem anúncios nem análises e só fala com o Telegram.

## Compilar

O projeto é Kotlin + Jetpack Compose (Material 3), com Room, WorkManager, OkHttp e Coil. O workflow em `.github/workflows/build.yml` compila o APK no GitHub Actions a cada push e o publica em Releases.

## Créditos

- Criado por **LKZZZ14**, desenvolvido com o **Claude** (Anthropic).
- Inspiração visual: a organização de galeria do **Google Fotos** (linha do tempo por dia, abas Fotos, Álbuns e Nuvem) e o app **[CloudGallery](https://github.com/AKS-Labs/CloudGallery)**, de AKS-Labs, que usa o mesmo conceito de backup via Telegram. O Nimbo foi escrito do zero, sem copiar código desses projetos.
- O Nimbo não é afiliado ao Google nem ao Telegram. Google Fotos e Telegram são marcas dos seus respectivos donos.

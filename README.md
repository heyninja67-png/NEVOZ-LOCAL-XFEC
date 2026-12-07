# NEVOZ Local Desktop — Linux XFCE ARM64

Esta versão integra um desktop Linux ARM64 local ao aplicativo NEVOZ, mantendo a interface existente em `index.html`, `styles.css` e `app.js`.

## O que foi integrado

- O aplicativo NEVOZ continua abrindo primeiro na interface WebView em paisagem.
- O botão **Salvar e abrir desktop** salva o perfil e abre o motor nativo Linux.
- O motor usa PRoot (sem root), Arch Linux ARM64 e o ambiente gráfico XFCE.
- O Linux aparece em uma atividade Android nativa, renderizada pelo compositor Wayland do motor.
- A primeira abertura baixa o root filesystem e instala o desktop; a tela de progresso é personalizada para o NEVOZ.
- Depois da instalação, voltar ao NEVOZ e tocar em **Abrir Linux** inicia a sessão local já instalada.
- Os arquivos do Linux são guardados no armazenamento privado do aplicativo. Apagar os dados/desinstalar o NEVOZ também apaga esse ambiente.
- O workflow baixa o motor upstream num commit fixo, aplica a integração NEVOZ e compila o APK ARM64.

## Importante: isto não é Linux Mint nem Cloud PC

O motor integrado usa **Arch Linux ARM64 + XFCE**, não Linux Mint. As imagens oficiais atuais do Linux Mint são `amd64`; para usar um desktop ARM64 diretamente no Android sem emular uma CPU x86, esta integração utiliza Arch Linux ARM64. Não mostramos o nome Mint como se fosse o sistema instalado.

Este modo também **não é uma VM remota ou um servidor de Cloud PC**. O próprio celular executa o ambiente Linux. CPU, RAM, armazenamento e bateria são recursos do aparelho. Nenhuma outra pessoa recebe acesso remoto ao telefone por causa desta integração.

## Requisitos e impacto no telefone

- Android 7.0 (API 24) ou superior.
- Processador ARM64 (`arm64-v8a`). APK exclusivamente ARM64.
- Pelo menos **4 GB livres** para a primeira instalação do sistema base e dos componentes; espaço adicional pode ser necessário conforme os aplicativos instalados.
- Internet na primeira inicialização e durante atualizações do Linux. Após instalado, o desktop básico pode abrir sem baixar novamente o root filesystem.
- Um aparelho com 4 GB de RAM pode ter desempenho limitado. O Android, os aplicativos em segundo plano e o XFCE compartilham a mesma memória. Feche aplicativos que não estiver usando; mantenha o aparelho ventilado e conectado à energia durante a instalação quando possível.
- Em Android 12 ou superior, o limitador de processos filhos em segundo plano pode encerrar processos Linux. Se o desktop fechar sozinho, consulte as opções do desenvolvedor do Android; em vários aparelhos Android 14+ existe a opção **Desativar restrições de processos filhos**. A disponibilidade e o nome podem variar por fabricante.
- Não há garantia de funcionamento ou desempenho em todos os modelos. O APK precisa ser instalado e testado em aparelho físico ARM64.

O projeto Local Desktop upstream descreve um ambiente Arch ARM em PRoot, compositor Wayland nativo no Android e sessão XFCE. O root filesystem é baixado na primeira execução; o upstream indica cerca de 4 GB de espaço livre e Android 7+ ARM64 como requisitos básicos. Consulte `THIRD_PARTY/NOTICE.md` para a origem e a licença.

## Como funciona por dentro

```text
NEVOZ (index.html / WebView)
        │ botão Abrir Linux
        ▼
MainActivity.java + NevozBridge
        │ abre a NativeActivity
        ▼
Compositor Wayland nativo (Android)
        │ desenha a área de trabalho
        ▼
PRoot (sem root)
        │ usa o kernel Android
        ▼
Arch Linux ARM64 + XFCE
        └── Firefox, terminal, arquivos e outros apps Linux
```

O PRoot cria uma visão de sistema de arquivos Linux em espaço de usuário; não emula um processador x86 nem inicializa um kernel Linux separado. O desktop é um ambiente local e não deve ser confundido com um Windows/Linux virtualizado em servidor.

## Compilar pelo GitHub Actions

1. Envie esta pasta para o seu repositório GitHub.
2. Abra **Actions** no repositório.
3. Escolha **Build NEVOZ Local Desktop APK**.
4. Toque em **Run workflow**.
5. Quando o job terminar com sucesso, abra o artefato `NEVOZ-Local-XFCE-ARM64-debug` e baixe o APK.

O workflow usa Java 17, Gradle 8.14.3, Rust stable e o NDK r28. Ele baixa o repositório `localdesktop/localdesktop.github.io` no commit fixo `94249de31cd8051700182f60de8bb15086fab793`, executa `scripts/prepare_nevoz_engine.py` e compila o APK com xbuild. A versão do motor e o commit são intencionalmente fixados para não incorporar silenciosamente atualizações futuras.

## Estrutura relevante

- `app/src/main/assets/`: interface NEVOZ original (`index.html`, `styles.css`, `app.js` e PNGs).
- `engine-integration/java/com/nevoz/app/MainActivity.java`: ponte WebView → atividade nativa Linux e verificação local de ARM64/armazenamento.
- `scripts/prepare_nevoz_engine.py`: adapta o projeto upstream na etapa de build.
- `.github/workflows/android-build.yml`: compilação APK no GitHub Actions.
- `THIRD_PARTY/`: origem, commit e avisos do motor upstream.

O código-fonte completo do motor é obtido pelo workflow durante o build, não é duplicado neste ZIP. O link e o commit exatos estão em `THIRD_PARTY/UPSTREAM_COMMIT.txt`.

## O que ainda precisa ser validado

Este pacote contém a integração de código e o workflow de compilação, mas o APK ainda não foi compilado neste ambiente nem testado num telefone físico. A primeira compilação do GitHub Actions precisa concluir com sucesso. Depois, é necessário testar num Android ARM64 real: instalação inicial, abertura do XFCE, toque/teclado, som, suspensão/retomada e persistência do root filesystem. Não considere a integração estável até passar por esses testes.

## Licenças

O motor Local Desktop está sob GPL-3.0. Esta distribuição preserva sua atribuição, fixa a origem e inclui a licença GPL-3.0. Os pacotes do Arch Linux ARM e as dependências mantêm as suas próprias licenças. Veja `THIRD_PARTY/NOTICE.md`.

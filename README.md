# NEVOZ Local Desktop — Linux XFCE ARM64

Esta versão integra um desktop Linux ARM64 local ao NEVOZ com **interface principal Android nativa**. A navegação do aplicativo não usa mais a antiga tela inicial em HTML/WebView.

## O que foi integrado

- O NEVOZ abre em um painel Android **nativo**, horizontal, em tela cheia e sem rolagem, com um painel de sistemas lado a lado, ilustração de desktop desenhada no Android e cartões compactos para Linux e Windows 10.
- A logo original NEVOZ é usada na tela principal, no progresso da instalação e no ícone do aplicativo.
- O botão **Instalar e abrir** inicia o instalador; **Abrir meu Linux** inicia uma instalação já concluída.
- O motor usa PRoot (sem root), Arch Linux ARM64 e o ambiente gráfico XFCE.
- O Linux aparece em uma atividade Android nativa, renderizada pelo compositor Wayland do motor.
- A primeira abertura baixa o root filesystem e instala o desktop. A tela de progresso do instalador continua sendo uma página leve porque o motor upstream envia o progresso por WebSocket.
- O download do sistema tenta seis conexões HTTP Range em paralelo, com blocos retomáveis, buffer de escrita de 1 MiB e fallback automático para uma conexão quando o servidor não suporta faixas. Arquivos parciais são preservados entre tentativas/reaberturas.
- O `pacman` usa até seis downloads paralelos. O primeiro lote foi enxugado para o núcleo XFCE, Wayland, ferramentas de arquivo, fontes leves e áudio. O teclado virtual extra e os portais de desktop foram retirados porque a edição Android já fornece o teclado do aparelho; Firefox e Evince também ficam fora da instalação inicial.
- Depois da instalação, tocar em **Abrir meu Linux** inicia a sessão local sem baixar novamente o sistema base.
- Os arquivos do Linux são guardados no armazenamento privado do aplicativo. Apagar os dados/desinstalar o NEVOZ também apaga esse ambiente.
- O workflow baixa o motor upstream num commit fixo, aplica a integração NEVOZ e compila o APK ARM64.

## Windows 10: cartão experimental, não instalador ativo

O painel mostra Windows 10 como opção futura/experimental, mas não inicia uma VM nesta versão. O motor NEVOZ atual executa Arch Linux ARM64 em PRoot, sem root. Um exemplo de Windows 10 ARM64 em Android com aceleração QEMU/KVM exige kernel com KVM, `/dev/kvm` e acesso privilegiado; esses requisitos não são garantidos em Android comum. Projetos que tentam iniciar Windows por QEMU sem virtualização apontam consumo elevado de memória, armazenamento e desempenho reduzido; um projeto atual de Windows em Android recomenda 8 GB de RAM e cerca de 35 GB livres. Por isso, não é correto prometer uma VM de Windows 10 utilizável num celular com 4 GB. O cartão é informativo e mostra os requisitos, sem iniciar uma instalação falsa. Veja as fontes na seção de referências.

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
NEVOZ NativeActivity Launcher (Java)
        │ botão Instalar / Abrir Linux
        ▼
android.app.NativeActivity
        │ inicia o instalador ou a sessão local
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

- `engine-integration/java/com/nevoz/app/MainActivity.java`: interface principal nativa Android, verificação de ARM64/armazenamento e inicialização do desktop.
- `assets/nevoz-icon.png`: logo original do NEVOZ e ícone do aplicativo.
- `app/src/main/assets/assets/nevoz-hero.png`: arte visual usada no cartão principal nativo.
- `scripts/prepare_nevoz_engine.py`: adapta o projeto upstream e aplica a otimização de download na etapa de build.
- `.github/workflows/android-build.yml`: compilação APK no GitHub Actions.
- `THIRD_PARTY/`: origem, commit e avisos do motor upstream.

O código-fonte completo do motor é obtido pelo workflow durante o build, não é duplicado neste ZIP. O link e o commit exatos estão em `THIRD_PARTY/UPSTREAM_COMMIT.txt`.

## O que ainda precisa ser validado

O código e o workflow precisam ser compilados novamente após estas alterações. A interface nativa foi organizada para caber numa única tela horizontal sem ScrollView, mas ainda precisa de validação visual num Android ARM64 real. O ajuste de download usa seis faixas paralelas quando suportadas, retoma blocos interrompidos e reduz pacotes do primeiro início; ainda assim, não garante taxa maior que a conexão, o espelho de pacotes ou o armazenamento do aparelho.

## Referências técnicas

- [Microsoft: Perguntas frequentes sobre PCs Windows baseados no ARM](https://support.microsoft.com/pt-br/windows/experience/platform-variants/windows-arm-based-pcs-faq) — informa o fim do suporte ao Windows 10 em 14 de outubro de 2025.
- [Windows 10 ARM64 em QEMU/KVM no Android](https://github.com/Creeeeger/WindowsInQemu) — exemplo de configuração que exige root, kernel KVM e `/dev/kvm` disponível.

## Licenças

O motor Local Desktop está sob GPL-3.0. Esta distribuição preserva sua atribuição, fixa a origem e inclui a licença GPL-3.0. Os pacotes do Arch Linux ARM e as dependências mantêm as suas próprias licenças. Veja `THIRD_PARTY/NOTICE.md`.

# NEVOZ Local Desktop — Linux XFCE ARM64

Esta versão integra um desktop Linux ARM64 local ao NEVOZ com **interface principal Android nativa**. A navegação do aplicativo não usa mais a antiga tela inicial em HTML/WebView.

## O que foi integrado

- O fundo de gotas azuis é uma arte vetorial original inspirada na referência enviada. A imagem de referência continha marca d’água Dreamstime e não foi redistribuída no APK.
- O wordmark NEVOZ usa contornos vetoriais gerados a partir da fonte Melon Squishy fornecida no ZIP; o arquivo OTF não é incluído no repositório nem no APK. A licença informada no ZIP é para uso pessoal; consulte `THIRD_PARTY/MELON-SQUISHY-NOTICE.md` antes de distribuir comercialmente.
- O NEVOZ abre em um painel Android **nativo**, horizontal e em tela cheia, com fundo original de gotas azuis, wordmark Melon Squishy e cards de sistema inspirados na biblioteca de consoles.
- A logo original NEVOZ é usada na tela principal, no progresso da instalação e no ícone do aplicativo.
- O botão **Instalar e abrir** inicia o instalador; **Abrir meu Linux** inicia uma instalação já concluída.
- O motor usa PRoot (sem root), Arch Linux ARM64 ou Debian 13 Trixie ARM64, ambos com ambiente gráfico XFCE.
- O Linux aparece em uma atividade Android nativa, renderizada pelo compositor Wayland do motor.
- A primeira abertura baixa o root filesystem e instala o desktop. A tela de progresso do instalador continua sendo uma página leve porque o motor upstream envia o progresso por WebSocket.
- O download de ambos os rootfs usa até seis conexões HTTP Range em paralelo, blocos retomáveis, buffer de escrita de 1 MiB e fallback automático quando o servidor não suporta faixas. Arquivos parciais são preservados entre tentativas.
- Arch usa até seis downloads paralelos pelo `pacman`; Debian usa `apt-get` em modo não interativo, fila de download concorrente, sem recomendações opcionais e sem iniciar serviços dentro do PRoot. O primeiro lote inclui XFCE, labwc, XWayland, PipeWire, ferramentas de arquivo, fontes e Firefox (Firefox ESR no Debian).
- Depois da instalação, tocar em **Abrir [distro]** inicia a sessão local sem baixar novamente o sistema base. As instalações ficam separadas: Arch em `files/arch` e Debian em `files/linux/debian`; trocar de opção não apaga nem substitui o outro sistema.
- Os arquivos do Linux são guardados no armazenamento privado do aplicativo. Apagar os dados/desinstalar o NEVOZ também apaga esse ambiente.
- O workflow baixa o motor upstream num commit fixo, aplica a integração NEVOZ e compila o APK ARM64.

## Windows 10: cartão experimental, não instalador ativo

O painel mostra Windows 10 como um terceiro card, marcado como em desenvolvimento, mas não inicia uma VM nesta versão. O motor NEVOZ atual executa Arch Linux ARM64 em PRoot, sem root. Um exemplo de Windows 10 ARM64 em Android com aceleração QEMU/KVM exige kernel com KVM, `/dev/kvm` e acesso privilegiado; esses requisitos não são garantidos em Android comum. Projetos que tentam iniciar Windows por QEMU sem virtualização apontam consumo elevado de memória, armazenamento e desempenho reduzido; um projeto atual de Windows em Android recomenda 8 GB de RAM e cerca de 35 GB livres. Por isso, não é correto prometer uma VM de Windows 10 utilizável num celular com 4 GB. O cartão é informativo e mostra os requisitos, sem iniciar uma instalação falsa. Veja as fontes na seção de referências.

## Distribuições disponíveis

- **Arch Linux ARM64** — instalação original preservada para quem já a possui.
- **Debian 13 Trixie ARM64** — opção adicional com rootfs menor e XFCE instalado por APT.

A primeira tela permite escolher entre as duas. **Debian 13 Trixie é o padrão para instalações novas**, porque seu arquivo-base ARM64 é menor. Se o aplicativo detectar um Arch já instalado de uma versão anterior, ele mantém o Arch selecionado. Cada distribuição tem seu próprio diretório; trocar de opção não apaga os arquivos do outro sistema. Alpine não aparece como opção instalável porque o repositório estável ARM64 verificado não oferece a versão de `labwc` exigida por este ambiente gráfico.

## Importante: isto não é Cloud PC

**Navegador:** Firefox foi adicionado à checagem e à instalação do Arch; Firefox ESR foi adicionado ao Debian. A checagem de dependências é repetida ao iniciar o desktop; por isso, um Arch que já tenha XFCE instalado, mas esteja sem Firefox, deve solicitar o pacote ausente na próxima abertura. Isso exige internet e pode adicionar um download considerável.

Os dois sistemas rodam localmente no Android por PRoot, não em uma VM remota ou servidor. CPU, RAM, armazenamento e bateria são recursos do próprio telefone.

Nenhuma pessoa recebe acesso remoto ao telefone por causa desta integração.

## Requisitos e impacto no telefone

- Android 7.0 (API 24) ou superior.
- Processador ARM64 (`arm64-v8a`). APK exclusivamente ARM64.
- Pelo menos **4 GB livres** para a primeira instalação do sistema base e dos componentes; espaço adicional pode ser necessário conforme os aplicativos instalados.
- Internet na primeira inicialização e durante atualizações do Linux. Após instalado, o desktop básico pode abrir sem baixar novamente o root filesystem.
- Um aparelho com 4 GB de RAM pode ter desempenho limitado. O Android, os aplicativos em segundo plano e o XFCE compartilham a mesma memória. Feche aplicativos que não estiver usando; mantenha o aparelho ventilado e conectado à energia durante a instalação quando possível.
- Em Android 12 ou superior, o limitador de processos filhos em segundo plano pode encerrar processos Linux. Se o desktop fechar sozinho, consulte as opções do desenvolvedor do Android; em vários aparelhos Android 14+ existe a opção **Desativar restrições de processos filhos**. A disponibilidade e o nome podem variar por fabricante.
- Não há garantia de funcionamento ou desempenho em todos os modelos. O APK precisa ser instalado e testado em aparelho físico ARM64.

O motor Local Desktop upstream fornece o compositor Wayland nativo no Android e a sessão XFCE em PRoot. Os rootfs Arch e Debian são baixados na primeira execução de cada distribuição. O Debian Trixie usa o arquivo ARM64 do Termux PRoot-Distro v4.29.0. Consulte `THIRD_PARTY/NOTICE.md` e `THIRD_PARTY/SIMPLE-ICONS-NOTICE.md`.

## Como funciona por dentro

```text
NEVOZ Native Launcher (Java)
        │ escolha Arch ou Debian
        ▼
NativeActivity + instalador local
        ▼
Compositor Wayland nativo (Android)
        ▼
PRoot (sem root)
        ▼
Arch Linux ARM64 ou Debian 13 Trixie + XFCE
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
- `assets/visuals/nevoz-hero.svg`: arte vetorial premium do desktop usada na tela principal.
- `assets/visuals/archlinux.svg` e `assets/visuals/debian.svg`: logotipos vetoriais CC0 convertidos em PNG durante o build.
- `scripts/prepare_nevoz_engine.py`: adapta o projeto upstream e aplica a otimização de download na etapa de build.
- `.github/workflows/android-build.yml`: compilação APK no GitHub Actions.
- `THIRD_PARTY/`: origem, commit e avisos do motor upstream.

O código-fonte completo do motor é obtido pelo workflow durante o build, não é duplicado neste ZIP. O link e o commit exatos estão em `THIRD_PARTY/UPSTREAM_COMMIT.txt`.

## O que ainda precisa ser validado

O progresso anterior ficava em 15% porque o motor upstream mostrava a etapa 3 de 13 (instalação dos pacotes), não o percentual real do download. A tela atual calcula o percentual de bytes baixados quando o servidor informa o tamanho e usa uma animação de atividade durante sincronização e instalação, sem inventar um percentual. A interface usa arte em arquivo e logotipos oficiais das distribuições; foi projetada para caber numa única tela horizontal, sem rolagem. Ainda precisa de validação visual num Android ARM64 real. A velocidade continua limitada pela conexão, pelos mirrors e pelo armazenamento.

## Referências técnicas

- [Microsoft: Perguntas frequentes sobre PCs Windows baseados no ARM](https://support.microsoft.com/pt-br/windows/experience/platform-variants/windows-arm-based-pcs-faq) — informa o fim do suporte ao Windows 10 em 14 de outubro de 2025.
- [Windows 10 ARM64 em QEMU/KVM no Android](https://github.com/Creeeeger/WindowsInQemu) — exemplo de configuração que exige root, kernel KVM e `/dev/kvm` disponível.

## Licenças

O motor Local Desktop está sob GPL-3.0. Esta distribuição preserva sua atribuição, fixa a origem e inclui a licença GPL-3.0. Os pacotes do Arch Linux ARM e as dependências mantêm as suas próprias licenças. Veja `THIRD_PARTY/NOTICE.md`.

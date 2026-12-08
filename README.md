# NEVOZ Local Desktop — Flutter UI + Linux XFCE ARM64

O NEVOZ está migrando sua interface principal para **Dart + Flutter**. O módulo `flutter_ui/` é compilado como AAR e incorporado ao aplicativo Android existente por *Flutter add-to-app*. A interface não é uma página HTML nem uma imagem única: usa widgets Flutter, capas e ilustrações PNG/WebP individuais e uma ponte nativa para as ações reais.

## Arquitetura da mega atualização

- **Interface:** Flutter/Dart em `flutter_ui/`, com layout horizontal inspirado na experiência de biblioteca de console, navegação, cartões visuais, estados e tela de diagnóstico.
- **Integração Android:** `NevozFlutterActivity.kt` expõe o canal `com.nevoz.app/nevoz_platform`; ele aciona as Activities já existentes para Linux/PRoot e Windows/QEMU.
- **Motor virtual:** o código Kotlin/Java/Rust do PRoot, Wayland, QEMU e VNC permanece no Android nativo. A migração visual não substitui o motor.
- **Recursos visuais:** o workflow copia os WebP já versionados em `assets/visuals/` para o módulo Flutter e converte a arte vetorial de Mint para PNG.
- **Compilação:** GitHub Actions instala Flutter stable 3.50.2, executa análise e testes Dart, compila o AAR e depois inclui sua dependência no APK ARM64.
- **Diagnóstico Linux:** a saída de instalação é registrada em `files/nevoz-logs/<distro>-install.log`. O stdout e o stderr dos comandos de instalação são mesclados e salvos para permitir inspeção e compartilhamento pela tela Diagnóstico do Flutter.
- **Debian:** a instalação passa a fazer até três tentativas, em vez de repetir dez vezes sem mostrar os detalhes. O log informa as linhas reais do APT e o caminho do arquivo de diagnóstico.
- **Mint Edition:** é uma edição visual baseada no Debian 13 ARM64 + XFCE, com Arc-Dark, Papirus-Dark, Plank e Whisker Menu. **Não é uma imagem oficial do Linux Mint ARM64**; a tela identifica a base Debian para não confundir a distribuição.
- **Preservação:** Arch continua em `files/arch`, Debian em `files/linux/debian`, Mint Edition em `files/linux/mint` e Windows em `files/windows10/`. As instalações são separadas e não são apagadas ao trocar de ambiente.

## O que já existia e permanece

- O fundo de gotas azuis é uma arte vetorial original. A imagem de referência continha marca d’água Dreamstime e não foi redistribuída no APK.
- O wordmark NEVOZ usa contornos vetoriais gerados a partir da fonte Melon Squishy fornecida no ZIP; o arquivo OTF não é incluído no repositório nem no APK. A licença informada no ZIP é para uso pessoal; consulte `THIRD_PARTY/MELON-SQUISHY-NOTICE.md` antes de distribuir comercialmente.
- O motor usa PRoot (sem root), Arch Linux ARM64 ou Debian 13 Trixie ARM64, ambos com ambiente gráfico XFCE.
- O botão **Instalar e abrir** inicia o instalador; **Abrir meu Linux** inicia uma instalação já concluída.
- O motor usa PRoot (sem root), Arch Linux ARM64 ou Debian 13 Trixie ARM64, ambos com ambiente gráfico XFCE.
- O Linux aparece em uma atividade Android nativa, renderizada pelo compositor Wayland do motor.
- **Teclado Android no Linux:** o teclado virtual do celular é habilitado por padrão. O Firefox é iniciado com suporte nativo a Wayland para que o foco dos campos de texto possa solicitar o teclado Android automaticamente, sem depender do teclado virtual separado do desktop.
- A primeira abertura baixa o root filesystem e instala o desktop. A tela de progresso do instalador continua sendo uma página leve porque o motor upstream envia o progresso por WebSocket.
- O download de ambos os rootfs usa até seis conexões HTTP Range em paralelo, blocos retomáveis, buffer de escrita de 1 MiB e fallback automático quando o servidor não suporta faixas. Arquivos parciais são preservados entre tentativas.
- Arch usa até seis downloads paralelos pelo `pacman`; Debian usa `apt-get` em modo não interativo, fila de download concorrente, sem recomendações opcionais e sem iniciar serviços dentro do PRoot. O primeiro lote inclui XFCE, labwc, XWayland, PipeWire, ferramentas de arquivo, fontes e Firefox (Firefox ESR no Debian).
- Depois da instalação, tocar em **Abrir [distro]** inicia a sessão local sem baixar novamente o sistema base. As instalações ficam separadas: Arch em `files/arch` e Debian em `files/linux/debian`; trocar de opção não apaga nem substitui o outro sistema.
- Os arquivos do Linux são guardados no armazenamento privado do aplicativo. Apagar os dados/desinstalar o NEVOZ também apaga esse ambiente.
- O workflow baixa o motor upstream num commit fixo, aplica a integração NEVOZ e compila o APK ARM64.

## Windows 10 por QEMU TCG — terceiro ambiente independente

O Windows 10 agora tem uma tela própria no terceiro card da interface. O ambiente usa QEMU ARM64 para executar um convidado x86_64. O motor tenta usar KVM quando `/dev/kvm` está acessível e faz fallback para emulação **TCG multi-thread** nos Android comuns. Não depende do rootfs do Arch nem do Debian, e seus arquivos ficam isolados em `files/windows10/`.

- **Motor:** QEMU para Android ARM64, baixado sob demanda dos pacotes oficiais do Termux. O APK não carrega o QEMU nem uma imagem do Windows. Ao iniciar, tenta KVM e usa TCG multi-thread como fallback.
- **Mídia:** a tela do Windows oferece um atalho para a página oficial de download da Microsoft e permite selecionar uma ISO x64 já baixada. O NEVOZ copia a imagem para o armazenamento privado; o Windows não é incluído no APK.
- **Disco:** o aplicativo cria um disco virtual RAW com capacidade de 40 GB. O arquivo é separado dos diretórios `files/arch` e `files/linux/debian`; o espaço físico utilizado cresce conforme o Windows grava dados.
- **Memória:** aparelhos com menos de 6 GB de RAM reservam 2 GB e 2 vCPUs para o convidado; aparelhos com mais memória podem usar até 3 GB e 4 vCPUs. Feche Arch/Debian e outros aplicativos antes de iniciar o Windows.
- **Primeiro boot:** use **Instalar pela ISO**. Quando o instalador terminar e o QEMU parar no reinício, toque em **Abrir pelo disco** para iniciar o Windows instalado.
- **Controles:** a tela usa VNC local do próprio QEMU com toque, mouse, teclado e Ctrl+Alt+Del.
- **Teclado Android no Windows:** no modo `AUTO: ON`, o teclado do celular aparece após um toque curto na tela do Windows. Como o VNC não informa se o ponto tocado é um campo de texto, o modo pode abrir também após outros toques; desligue `AUTO` no controle inferior e segure o botão do teclado para abri-lo manualmente.

O controlador verifica se `/dev/kvm` existe e está acessível antes de escolher a aceleração. Com KVM, tenta virtualização por hardware e mantém TCG como fallback; sem KVM, inicia diretamente em TCG multi-thread com buffer de tradução de 128 MiB para reduzir a pressão de memória. O modo TCG continua traduzindo instruções x86_64 para ARM64 por software e não equivale à aceleração de hardware. Em telefone com 4 GB de RAM, os 2 GB do convidado deixam pouca memória livre para o Android; a máquina pode ficar extremamente lenta, aquecer, consumir bateria ou não ser prática para uso diário.

A tela de controle agora usa uma arte original do NEVOZ como fundo de espera, escondida assim que chega o primeiro quadro real do VNC. Ela não é uma captura falsa do Windows. O app aguarda a porta VNC local ficar disponível antes de confirmar que o QEMU iniciou e oferece um painel de diagnóstico com o modo de aceleração e as últimas mensagens do log.

A ISO do Windows não é embutida nem redistribuída dentro do APK. Para evitar que cada pessoa tenha que procurar e importar manualmente um arquivo, o NEVOZ abre a página oficial de ISO da Microsoft dentro do próprio app; quando o site oferece o link direto, o Android baixa o arquivo e o NEVOZ importa a imagem automaticamente, mostrando o progresso real. Se o WebView não receber o link de download, ainda existe a opção de abrir a página no navegador ou selecionar uma ISO já baixada. A ISO e o disco virtual ocupam vários gigabytes no armazenamento do aparelho. Não é obrigatório inserir a chave durante a instalação: quando a opção aparecer, escolha “Não tenho uma chave do produto”. Para ativar, é necessária uma licença digital ou chave válida. O suporte regular do Windows 10 terminou em 14 de outubro de 2025; considere os riscos de segurança antes de usá-lo.

### Mobox e aplicativos Windows

O item **APPS WINDOWS** agora oferece ações para preparar e iniciar o Mobox pelo serviço oficial `RUN_COMMAND` do Termux. Ao escolher **PREPARAR MOBOX NO TERMUX**, o NEVOZ pede confirmação e envia ao Termux o comando de instalação indicado pelo projeto Mobox; **INICIAR MOBOX** envia o comando `mobox`. O NEVOZ não instala o Termux nem seus complementos em silêncio.

Para permitir a comunicação, o usuário precisa instalar e abrir o Termux, conceder ao NEVOZ a permissão Android **Executar comandos no Termux** e ativar `allow-external-apps=true` em `~/.termux/termux.properties`; depois, reiniciar o Termux. Também são necessários o aplicativo Termux:X11 e o pacote correspondente no Termux. Para controles de toque, é necessário o Input Bridge. Use a mesma origem de assinatura para Termux e seus complementos.

Mobox executa programas Windows usando Wine e Box64 no Termux; ele é um ambiente separado e não é um acelerador do QEMU. O projeto informa que VirGL pode funcionar em muitos celulares, mas recomenda Snapdragon com Adreno para melhor compatibilidade com Turnip/DXVK. Em uma GPU Mali, não há garantia de que jogos ou aplicativos específicos funcionem nem de que a aceleração seja rápida. O comando é enviado ao Termux, portanto ainda precisa ser testado em um aparelho físico com os complementos instalados.

### Quando o aparelho não oferece KVM

Para executar o **Windows 10 completo** localmente, o NEVOZ precisa virtualizar um PC x86_64. Sem `/dev/kvm`, o QEMU faz a emulação por software, que pode ser impraticável em celulares ARM64 de 4 GB. Não existe uma opção de software que transforme um Android comum em um host KVM por conta própria.

Quando o objetivo é apenas abrir programas Windows, uma rota diferente é usar uma camada de compatibilidade como [Winlator](https://www.winlator.org/), baseada em Wine e Box86/Box64. Ela pode executar aplicativos x86/x64 selecionados, mas **não instala nem inicia um Windows 10 completo**. Por isso, o NEVOZ mantém o QEMU para a tentativa de sistema completo e não apresenta Wine/Box64 como se fosse Windows.

### Windows 10 completo e navegador Firefox

O terceiro card inicia uma máquina QEMU x86_64 e instala o **Windows 10 completo** a partir da ISO x64 selecionada pelo usuário. O arquivo ISO é a mídia de instalação real do Windows; o NEVOZ não cria uma interface que imita o Windows, nem transforma Arch ou Debian em Windows. O conteúdo do Windows é gravado no disco virtual RAW de 40 GB e pode ser iniciado novamente pelo botão **Abrir pelo disco**.

O Windows não vem embutido no APK. Na configuração, escolha **Baixar pelo NEVOZ** para abrir a página oficial da Microsoft dentro do app. Depois de selecionar edição e idioma no site, o NEVOZ tenta receber o download oficial, acompanhar a transferência e importar a ISO para o armazenamento privado. Como os links da Microsoft são gerados dinamicamente e têm validade limitada, existe um caminho alternativo para abrir a página no navegador ou importar um arquivo ISO que já esteja salvo. O licenciamento e a ativação continuam sendo responsabilidade do usuário.

A tela da máquina virtual inclui a ação **INSTALAR FIREFOX 64-BIT**. Quando o Windows estiver iniciado e conectado à internet, ela executa no próprio Windows o download oficial da Mozilla para Windows x64 e inicia a instalação silenciosa. O Windows também costuma incluir Microsoft Edge, que pode ser usado para navegar e baixar outros programas. A instalação do Firefox depende da rede da máquina virtual estar funcionando.

Como o telefone é ARM64, o QEMU precisa emular o processador x86_64. O desempenho não é igual ao de um PC, e em aparelhos com 4 GB de RAM a máquina virtual pode ficar limitada. Arch Linux e Debian continuam independentes e não são removidos nem substituídos pelo Windows.

## Interface visual

A biblioteca inicial usa um layout horizontal inspirado em interfaces de console: área de destaque, navegação superior e cartões com capas visuais próprias para Arch Linux, Debian 13 e Windows 10. A tela de instalação Linux usa o mesmo fundo do sistema selecionado e mantém as quatro fases de progresso. A tela Windows tem seu próprio fluxo e progresso para baixar/importar a ISO oficial, criar o disco e iniciar a VM.

## Ambientes disponíveis

- **Arch Linux ARM64** — instalação original preservada para quem já a possui.
- **Debian 13 Trixie ARM64** — opção adicional com rootfs menor e XFCE instalado por APT.
- **Windows 10 x86_64** — terceira opção separada, executada por QEMU com KVM quando disponível ou TCG multi-thread como fallback.

A primeira tela permite escolher Arch ou Debian; o terceiro card abre a configuração do Windows 10. **Debian 13 Trixie é o padrão para instalações novas**, porque seu arquivo-base ARM64 é menor. Se o aplicativo detectar um Arch já instalado de uma versão anterior, ele mantém o Arch selecionado. Cada distribuição tem seu próprio diretório; trocar de opção não apaga os arquivos do outro sistema. Alpine não aparece como opção instalável porque o repositório estável ARM64 verificado não oferece a versão de `labwc` exigida por este ambiente gráfico.

## Importante: isto não é Cloud PC

**Navegador:** Firefox foi adicionado à checagem e à instalação do Arch; Firefox ESR foi adicionado ao Debian. A checagem de dependências é repetida ao iniciar o desktop; por isso, um Arch que já tenha XFCE instalado, mas esteja sem Firefox, deve solicitar o pacote ausente na próxima abertura. Isso exige internet e pode adicionar um download considerável.

Arch e Debian rodam localmente no Android por PRoot. O Windows 10 usa QEMU no próprio telefone, com tentativa de KVM e fallback para TCG multi-thread; não é uma VM remota ou servidor. CPU, RAM, armazenamento e bateria são recursos do aparelho.

Nenhuma pessoa recebe acesso remoto ao telefone por causa desta integração.

## Requisitos e impacto no telefone

- Android 7.0 (API 24) ou superior.
- Processador ARM64 (`arm64-v8a`). APK exclusivamente ARM64.
- Pelo menos **4 GB livres** para a primeira instalação do sistema base Linux e seus componentes; espaço adicional pode ser necessário. Para Windows, considere também o tamanho da ISO selecionada, o crescimento do disco virtual de 40 GB e os pacotes QEMU.
- Internet na primeira inicialização e durante atualizações do Linux. Após instalado, o desktop básico pode abrir sem baixar novamente o root filesystem.
- Um aparelho com 4 GB de RAM pode ter desempenho limitado. O Android, os aplicativos em segundo plano e o XFCE compartilham a mesma memória. O Windows reserva 2 GB para o convidado e pode deixar o Android com pouca memória livre. Feche aplicativos que não estiver usando; mantenha o aparelho ventilado e conectado à energia durante a instalação quando possível.
- Em Android 12 ou superior, o limitador de processos filhos em segundo plano pode encerrar processos Linux. Se o desktop fechar sozinho, consulte as opções do desenvolvedor do Android; em vários aparelhos Android 14+ existe a opção **Desativar restrições de processos filhos**. A disponibilidade e o nome podem variar por fabricante.
- Não há garantia de funcionamento ou desempenho em todos os modelos. O APK precisa ser instalado e testado em aparelho físico ARM64.

O motor Local Desktop upstream fornece o compositor Wayland nativo no Android e a sessão XFCE em PRoot. Os rootfs Arch e Debian são baixados na primeira execução de cada distribuição. O Debian Trixie usa o arquivo ARM64 do Termux PRoot-Distro v4.29.0. Consulte `THIRD_PARTY/NOTICE.md` e `THIRD_PARTY/SIMPLE-ICONS-NOTICE.md`.

## Como funciona por dentro

```text
NEVOZ Native Launcher
   ├── Arch Linux ARM64 ── PRoot ── XFCE
   ├── Debian 13 ARM64 ─── PRoot ── XFCE
   └── Windows 10 x86_64 ─ QEMU TCG ─ VNC local
```

PRoot fornece o ambiente Linux ARM64 em espaço de usuário. Windows é um convidado x86_64 executado no QEMU, que tenta KVM e usa TCG multi-thread quando KVM não está acessível. Os três ambientes têm arquivos separados e usam CPU, RAM, bateria e armazenamento do próprio telefone.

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

# Avisos de componentes de terceiros

## Local Desktop (motor Linux ARM64 + XFCE)

- Projeto: https://github.com/localdesktop/localdesktop.github.io
- Commit fixado usado pelo workflow: `94249de31cd8051700182f60de8bb15086fab793`
- Licença do projeto upstream: GNU General Public License v3.0 (GPL-3.0)
- O workflow baixa o código-fonte desse commit para `engine/` antes de compilar. O NEVOZ não afirma ser autor do motor Local Desktop.
- O código de integração NEVOZ usa uma Activity inicial Android nativa, mantém apenas a tela de progresso de instalação em WebView, adiciona seleção de distro e desativa o endpoint Sentry do upstream.

A licença completa GPL-3.0 está em `LICENSE`. Consulte também os avisos de licenças dos pacotes Linux instalados dinamicamente no aparelho e das dependências do motor upstream. Consulte `THIRD_PARTY/MELON-SQUISHY-NOTICE.md` para a restrição de uso pessoal do wordmark tipográfico e `THIRD_PARTY/SIMPLE-ICONS-NOTICE.md` para os símbolos das distribuições. O root filesystem Arch Linux ARM e seus pacotes não são redistribuídos dentro deste ZIP.


## Windows 10: QEMU ARM64 (download on demand)

- O primeiro uso do recurso Windows baixa os pacotes `qemu-system-x86-64-headless` e suas dependências do repositório oficial Termux Main: https://packages.termux.dev/apt/termux-main
- A receita de compilação do pacote QEMU está em https://github.com/termux/termux-packages/tree/master/packages/qemu-system-x86-64-headless
- O pacote QEMU é distribuído pelo Termux sob licença GPL-2.0 (consulte os metadados/licença do pacote no repositório). Os binários QEMU são baixados diretamente no aparelho na primeira utilização; não são incorporados ao APK.
- O NEVOZ não inclui, baixa automaticamente ou redistribui uma ISO do Windows. O usuário seleciona uma imagem que esteja autorizado a utilizar e deve possuir a licença/chave apropriada.
- A emulação x86_64 usa QEMU TCG por software. Não há promessa de aceleração KVM em Android comum.

## Dependências da tela Windows

- Apache Commons Compress 1.26.0: https://commons.apache.org/proper/commons-compress/
- XZ for Java 1.9: https://tukaani.org/xz/java.html
- kotlinx.coroutines Android 1.8.1: https://github.com/Kotlin/kotlinx.coroutines

Consulte os avisos/licenças publicados por cada mantenedor das dependências incluídas no APK.
## Componentes Linux instalados na primeira execução

O motor baixa um root filesystem Arch Linux ARM64 ou Debian 13 Trixie ARM64 e instala XFCE e os componentes necessários a partir dos repositórios de cada distribuição. Cada pacote mantém sua licença e os avisos do seu mantenedor. Os rootfs não são redistribuídos dentro deste ZIP; são baixados no primeiro uso. Nenhuma imagem ISO do Linux Mint ou do Windows é incluída.

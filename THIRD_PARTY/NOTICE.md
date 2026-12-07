# Avisos de componentes de terceiros

## Local Desktop (motor Linux ARM64 + XFCE)

- Projeto: https://github.com/localdesktop/localdesktop.github.io
- Commit fixado usado pelo workflow: `94249de31cd8051700182f60de8bb15086fab793`
- Licença do projeto upstream: GNU General Public License v3.0 (GPL-3.0)
- O workflow baixa o código-fonte desse commit para `engine/` antes de compilar. O NEVOZ não afirma ser autor do motor Local Desktop.
- O código de integração NEVOZ altera a tela de instalação, adiciona a Activity inicial em WebView, integra o botão de abertura do desktop e desativa o endpoint Sentry do upstream.

A licença completa GPL-3.0 está em `LICENSE`. Consulte também os avisos de licenças dos pacotes Linux instalados dinamicamente no aparelho e das dependências do motor upstream. O root filesystem Arch Linux ARM e seus pacotes não são redistribuídos dentro deste ZIP.

## Componentes Linux instalados na primeira execução

O motor baixa um root filesystem Arch Linux ARM64 e instala XFCE e aplicativos necessários a partir dos repositórios configurados pelo projeto upstream. Cada pacote mantém a sua própria licença e os avisos do seu mantenedor. Nenhuma imagem ISO do Linux Mint ou do Windows é incluída.

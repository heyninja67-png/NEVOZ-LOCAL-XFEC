# Avisos de componentes de terceiros

## Local Desktop (motor Linux ARM64 + XFCE)

- Projeto: https://github.com/localdesktop/localdesktop.github.io
- Commit fixado usado pelo workflow: `94249de31cd8051700182f60de8bb15086fab793`
- Licença do projeto upstream: GNU General Public License v3.0 (GPL-3.0)
- O workflow baixa o código-fonte desse commit para `engine/` antes de compilar. O NEVOZ não afirma ser autor do motor Local Desktop.
- O código de integração NEVOZ usa uma Activity inicial Android nativa, mantém apenas a tela de progresso de instalação em WebView, adiciona seleção de distro e desativa o endpoint Sentry do upstream.

A licença completa GPL-3.0 está em `LICENSE`. Consulte também os avisos de licenças dos pacotes Linux instalados dinamicamente no aparelho e das dependências do motor upstream. Consulte `THIRD_PARTY/MELON-SQUISHY-NOTICE.md` para a restrição de uso pessoal do wordmark tipográfico e `THIRD_PARTY/SIMPLE-ICONS-NOTICE.md` para os símbolos das distribuições. O root filesystem Arch Linux ARM e seus pacotes não são redistribuídos dentro deste ZIP.

## Componentes Linux instalados na primeira execução

O motor baixa um root filesystem Arch Linux ARM64 ou Debian 13 Trixie ARM64 e instala XFCE e os componentes necessários a partir dos repositórios de cada distribuição. Cada pacote mantém sua licença e os avisos do seu mantenedor. Os rootfs não são redistribuídos dentro deste ZIP; são baixados no primeiro uso. Nenhuma imagem ISO do Linux Mint ou do Windows é incluída.

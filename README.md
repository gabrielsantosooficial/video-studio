# GSO VIDEO STUDIO

Editor de vídeo Android nativo da marca Gabriel Santos Oficial.

## Estado atual — versão 1.0.0

Esta primeira versão funcional inclui:
- Importação de um ou vários vídeos pelo seletor de arquivos do Android.
- Pré-visualização com controles de reprodução.
- Timeline de clipes importados, com seleção, reordenação e remoção.
- Ajuste dos pontos de entrada e saída do clipe selecionado.
- Renderização MP4 local com AndroidX Media3 Transformer.
- Cópia do resultado para Filmes/GSO Video Studio na galeria.
- Interface escura com acentos laranja, otimizada para telas móveis.

## Limites desta versão

A timeline permite organizar vários clipes, mas a exportação atual renderiza somente o clipe selecionado. Composição/exportação de todos os clipes em sequência, múltiplas pistas independentes, transições, keyframes, filtros avançados, títulos animados e mixagem multipista ainda não estão implementados. Esses recursos não devem ser considerados disponíveis nesta versão.

## Build

O workflow .github/workflows/android.yml compila app-debug.apk com Java 17, Gradle 8.9 e Android SDK 35. O APK de depuração é destinado à instalação de testes e não é uma versão assinada para distribuição na Play Store.

## Requisitos

- Android 7.0 (API 24) ou superior.
- Permissão de leitura concedida pelo seletor de arquivos do Android.
- Espaço livre para os arquivos de origem e o vídeo renderizado.

## Tecnologias

- Java 17
- Android Gradle Plugin 8.7.3
- AndroidX Media3 1.6.1 (ExoPlayer, UI e Transformer)

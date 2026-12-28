# Instruções para o Claude

## Idioma
- **Responda sempre em português do Brasil (pt-BR)**, em todas as mensagens ao usuário, inclusive relatórios,
  resumos e perguntas. Isso vale para qualquer sessão neste repositório.
- Código, identificadores e mensagens de commit continuam em inglês (padrão do projeto); comentários seguem o
  estilo do código ao redor.

## Projeto
- VitaGenesis: backport da geração de mundo da 1.18+ para Minecraft 1.7.10 / Forge 10.13.4.1614, para o modpack
  TEOF 4.1 (servidor Crucible). Primeira parte: a camada profunda do Below Core (Y < 0) inteira (preenchimento,
  piso, minérios e cavernas). O Below Core é só core/API; o conteúdo abaixo de 0 é do VitaGenesis
  (`docs/BELOWCORE-HANDOFF.md`).
- Depende do Below Core (API `com.akashiic.bellow.api`, versão ≥ 4) e usa os blocos do Et Futurum Requiem.
  As cavernas de enxofre e gelo, as plantas de superfície e os oceanos precisam dos blocos do fork Et Futurum Chrono; sem eles
  ficam desligadas. Só servidor: não adiciona blocos, itens nem pacotes.
- Regra de ouro: **nada em Y ≥ 0 é alterado num chunk que já existe** (o mundo acima de 0 já está pré-gerado). A
  geração da camada escreve só pela API do Below Core, que só aceita `minY..-1`. As exceções acima de 0,
  só em chunks novos: o pacote `surface` (plantas e oceanos; decisão do dono do projeto em 2026-12-23), com a marca
  gravada no chunk (`NewChunks`), desligável em `surface.plants` e `surface.oceans`; e as estruturas acima de 0
  do pacote `structure`, que só nascem onde nenhum chunk do lugar delas existia, desligáveis em `structures`;
  e o Nether da 26.4 (pacote `nether`, pedido do dono do projeto em 2026-12-26), inteiro em chunks novos do Nether,
  desligável em `nether.enabled` (ligado por padrão desde 2026-12-27, depois dos testes no TEOF);
  e o relevo da superfície da 26.4 (pacote `overworld`, pedido do dono do projeto em 2026-12-27), só em chunks novos do
  mundo normal, desligável em `overworld.enabled` (ligado por padrão desde 2026-12-27, depois dos testes no TEOF com
  Crucible); o subterrâneo, as estruturas e as plantas desses
  chunks também são os da 26.4 (`docs/DESIGN.md` §8.9 a §8.11);
  e o End da 26.4 (pacote `end`), inteiro em chunks novos do End, desligável em `end.enabled` (ligado por
  padrão desde 2026-12-28, depois dos testes no TEOF com Crucible)
  (`docs/DESIGN.md` §3.4).
- Arquitetura e decisões em `docs/DESIGN.md`; uso em `README.md`.
- Prioridade: qualidade técnica e segurança acima de velocidade; testar com evidência antes de afirmar.
- Limitações do Below Core ou da API: pare e reporte ao usuário (ele corrige o Below Core); não contorne com
  mixins no Below Core.

## Build e testes
- Precisa de um checkout do Below Core compilado ao lado (`../BelowCore`, `./gradlew build` lá) ou
  `-Pbellow.dir=<caminho>`. O código compila contra o `-api.jar` do Below Core: só a API pública é visível.
- `VERSION=0.1.0-beta.9 ./gradlew build` (não há tag git); `./gradlew test` roda os testes unitários.
- `tools/selftest.sh [piso] ` (servidor dedicado, 3 fases: bootstrap → full → reload), por exemplo
  `tools/selftest.sh -64` e `tools/selftest.sh -128`. Com `-Petfuturum.jar=<jar -dev do Et Futurum Chrono>` testa
  também as cavernas de enxofre e gelo e as plantas.

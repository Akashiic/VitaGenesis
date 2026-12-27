# netherbench

Mede o Nether de qualquer conjunto de mods, com o jogo reofuscado (os jars do pack como são), em Java 21. Serve para
comparar o Nether da 1.7.10, o do Netherlicious e o novo na mesma máquina. Números de máquinas diferentes não se
comparam: rode a linha de base de novo junto com o que for medir.

## Como rodar

```sh
VERSION=0.0.0 ./gradlew netherbenchJar          # build/netherbench/netherbench.jar; não entra no jar do VitaGenesis
python3 tools/netherbench/server.py /tmp/nb/server <lwjgl3ify.jar> <lwjgl3ify-forgePatches.jar> \
    <unimixins.jar> <gtnhlib.jar> <endlessids.jar> <chunkapi.jar> <falsepatternlib.jar>
tools/netherbench.sh /tmp/nb/server /tmp/nb/cenarios /tmp/nb/saida vanilla netherlicious novo
```

- Os jars vêm do próprio pack. O EndlessIDs entra em todos os cenários porque os biomas do Nether usam IDs acima de 255.
- Cada cenário é uma pasta com `mods/` e `config/`. `vanilla` é uma pasta vazia. O Netherlicious é All Rights Reserved:
  baixe de `cursemaven.com` (projeto 385860, arquivo 4363437), use a config do pack e nunca o versione.
- `JAVA=<caminho do java 21>` escolhe a JVM. O pack roda em 21, e outra versão dá outros números.
- Uma JVM por cenário e semente, uma por vez e alternando os cenários. A máquina precisa estar livre: o script espera a
  carga cair e desiste se ela não cair.
- Com o pack inteiro: `HEAP=8G JFLAGS="-DragonAPI_disable_ASM_CHUNKGENERATIONEVENT -Dnetherbench.players=10"`. Os
  cenários `teof` e `teof-sem-nl` saem do pack do cliente com `tools/netherbench/pack.sh`.
- Prova rápida, sem valor de medida: `SEEDS=1 LOAD=9 JFLAGS="-Dnetherbench.side=5 -Dnetherbench.warmup=5
  -Dnetherbench.ticks=5 -Dnetherbench.settle=2 -Dnetherbench.calm=2"`.

## O que mede

**Geração.** Depois de aquecer com 576 chunks longe dali, gera 9 quadrados de 12×12 chunks separados por 100, em fila,
sem tick no meio. Três etapas por chunk, cada uma com média, p50, p95, p99, máximo e memória alocada:

| etapa | o que é |
|---|---|
| `TERRAIN` | `provideChunk` do gerador: terreno, superfície, cavernas |
| `POPULATE` | `populate` do gerador: as features dele |
| `MODS` | `GameRegistry.generateWorld`: os geradores registrados por mods (minérios do Netherlicious incluídos) |

- "own" desconta os chunks feitos dentro da etapa; "with what it set off" inclui, e é o que o tick espera.
- **Cascata** é chunk criado enquanto outro era populado. `cascades.csv` diz a classe que o pediu.
- `generators.csv` dá o tempo de cada gerador de mod. `blocks.csv` dá blocos e biomas por chunk. O hash do mundo em
  `summary.txt` diz se duas versões geraram a mesma coisa.

**Ticks.** 200 ticks por fase, depois de 100 de espera; "server" é o tick inteiro, "nether" só a dimensão -1.

| fase | o que é |
|---|---|
| `EMPTY` | ninguém online |
| `STILL` | um jogador parado, mobs nascendo sozinhos |
| `NOMOBS`, `MOBS`, `NOMOBS2` | o mesmo jogador, sem mob nenhum, com 200 mobs sorteados da lista de spawn do lugar, e sem nenhum de novo |
| `FLY1`, `FLY10`, `FLY20` | jogadores voando a 0,55 bloco por tick para terreno novo, a 1024 blocos um do outro |

O custo de 200 mobs é `MOBS` menos a média de `NOMOBS` e `NOMOBS2`. O primeiro jogador espera 1200 ticks antes de
`STILL`, porque a lava do terreno novo escorre por muito tempo. Nas fases `FLY`, gerar o chunk entra em "server" e não em
"nether": acontece quando o jogador anda, antes do tick do mundo.

## Limites

- Jogadores são simulados no servidor: os pacotes são montados e descartados, sem compressão nem rede.
- Forge puro, sem o orçamento de geração do Hodgepodge, a menos que o cenário traga o pack.
- Não mede FPS.
- As etapas são cronometradas por um coremod em `ChunkProviderServer` e `GameRegistry`. Se outro mod trocar essas
  chamadas, a etapa aparece como `never called`; o log diz quantas chamadas foram ligadas em cada classe (3 na primeira).
  `-Dnetherbench.dump=true` grava as classes como chegaram.
- `POPULATE` deixa de fora a luz inicial do chunk, que o servidor faz antes; ela está em "whole cost per chunk made".

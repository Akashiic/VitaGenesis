# VitaGenesis — Arquitetura

> Backport da geração de mundo da 1.18+ para Minecraft 1.7.10 (Forge 10.13.4.1614), feito para o modpack TEOF 4.1
> (servidor Crucible). Primeira parte: as cavernas da camada profunda do Below Core (Y < 0), com os blocos do
> Et Futurum Requiem (EFR) 2.6.59-GTNH.

## 1. Escopo e regra de ouro

O mundo de produção já está pré-gerado de Y 0 a 256. O Below Core acrescenta a camada abaixo de 0 e a gera chunk a
chunk quando cada um é carregado (inclusive os antigos, por retrogen). O VitaGenesis dá forma a essa camada como a
1.18 faz: cavernas, aquíferos, veios, biomas de caverna e seus recursos.

**Nada em Y ≥ 0 é alterado num chunk que já existe.** Na camada não é só cuidado do VitaGenesis: toda escrita passa
pela API do Below Core, que só aceita `minY..-1`. As exceções só valem em chunks novos: as plantas de superfície
(§8.2), os oceanos (§8.3), as estruturas acima de 0, inclusive as do Nether (§8.5 e §8.6), e o próprio Nether (§3.2). As
cavernas ainda se fecham antes de Y 0 (§4.4), então nunca se abrem para o mundo 1.7.10 de cima
(cuja camada Y 0 é sólida: era bedrock e o Below Core a troca pelo bloco profundo).

## 2. Integração com o Below Core

O VitaGenesis é um `IDeepGenerator` registrado em `BellowAPI.registerGenerator` (API ≥ 4, conferida em tempo de
execução com `BellowAPI.apiVersion()`). Ele compila contra o `-api.jar` do Below Core: nada fora do pacote
`com.akashiic.bellow.api` fica visível. A ordem por chunk espelha a 1.18 (ruído e carvers, depois features):

| etapa do Below Core | VitaGenesis | vizinhança | 1.18 |
|---|---|---|---|
| cria as seções de `minY..-1` | — | — | — |
| `generateTerrain` | a camada (preenchimento e piso de bedrock, `layer/DeepLayer`), cavernas por ruído, aquíferos, veios de ferro, carvers (§3–§6) | só o chunk | `NOISE`, `CARVERS`, `bedrock_floor` |
| `decorate` | recursos de caverna e minérios no passo `UNDERGROUND_ORES` (§8; `layer/Ores` pelo `placeOre`/`placeBlob` do Below Core) | 3×3 | `FEATURES` |
| etapa de luz do Below Core, quando os 5×5 estão decorados | — | 5×5 | `LIGHT` |
| `onLit` | fluidos com lado aberto começam a escorrer (§9) | 5×5 | *fluid ticks* |

Cada etapa roda uma vez por chunk, e o Below Core grava com o chunk o que cada gerador já fez: uma etapa que não pôde
rodar antes de o chunk descarregar (ou de o servidor parar) roda na próxima carga. Chunks cujo subsolo foi gerado antes
de o VitaGenesis existir nunca chegam a ele, então ele não escava onde jogadores possam ter construído. Mesmo num
chunk que chega ao `generateTerrain` (retrogen), só é escavado o bloco de preenchimento do Below Core e a pedra base
(`BellowAPI.isDeepFill`/`isBaseStone`); o resto foi posto por jogadores ou mods.

**Dimensões.** O VitaGenesis só gera nas dimensões de `layer.dimensions` (padrão: 0), pelo `appliesTo`. Uma
dimensão com subsolo próprio (a Mining e a The Other do Akashic ATM Family) é reclamada pelo mod dono com o
`BellowAPI.claimDimension` (Below Core API 5), e nela o VitaGenesis nem é consultado; uma dimensão que um admin
habilite à mão em `general.dimensions` fica com a camada provisória do Below Core, a menos que esteja na lista.
O `appliesTo` é lido uma vez por mundo: mudar a lista só afeta chunks gerados depois.

O `version()` do gerador leva a configuração do terreno: o Below Core grava a versão por dimensão e avisa no log quando
ela muda entre sessões (chunks novos não casariam com os antigos nas bordas).

O estágio de terreno é função pura da semente, da posição do chunk e da configuração. Ele toca só o chunk e escreve
direto nas seções profundas, então as bordas casam em qualquer ordem de geração (medido: vizinhos concordam 99,3%
através da borda e 99,4% dentro do chunk).

### 2.1 A camada é do VitaGenesis

O VitaGenesis gera a camada profunda inteira; o Below Core só a guarda, ilumina e envia (`docs/BELOWCORE-HANDOFF.md`).
No `generateTerrain`, `DeepLayer` escreve o preenchimento (`layer.fillBlock`, `auto` = deepslate do EFR) e o piso
da 1.18 (`verticalGradient("bedrock_floor", aboveBottom(0), aboveBottom(5))`, com o mesmo `RandomState` posicional da
1.18) em toda posição livre: ar, o preenchimento, pedra base e bedrock na faixa do piso. Qualquer outro bloco foi
posto por jogadores ou mods (retrogen) e fica. O Below Core (API 4) entrega as seções vazias, ou com a camada
provisória de pedra dele num chunk feito quando nenhum gerador estava instalado, que é substituída; o self-test
esvazia a camada de um chunk e confere.

Os minérios (`layer/Ores`) são a lista da 1.18 abaixo de 0, que antes era do Below Core, com a mesma colocação (contagem
ou raridade, quadrado, altura uniforme ou triangular, filtro de montanha da esmeralda, contagem escalada para pisos
diferentes de −64) e agora no passo certo da 1.18 (`UNDERGROUND_ORES`, depois dos geodos e das masmorras). Os veios
passam pelo `IDeepRegion.placeOre`/`placeBlob` do Below Core: pedra vira o minério, deepslate e tufo a variante de
deepslate do `DeepslateOreRegistry` do Et Futurum. Os minérios de outros mods (`layer.packOres` + `layer.extraOres`) usam o mesmo
caminho: o minério original do mod (pelo dicionário de minérios, ignorando a variante do EFR de mesmo nome) vira o
Deepslate Draconium, Deepslate Certus Quartz etc. do Et Futurum (`modcompat.cfg: moddedDeepslateOres`). Os geradores
desses mods nunca descem abaixo de 0 (o Below Core bloqueia a geração legada ali); sem isso a camada não teria
nenhum minério deles.

**Padrões medidos no pack.** A lista de minérios que o Et Futurum converte vem do próprio registro dele
(`DeepslateOreRegistry`, lido por reflexão e listado no log ao iniciar: 220 entradas no TEOF 4.1, a maioria de planetas,
Nether e End). A fase `bootstrap` do self-test grava `vitagenesis-ore-survey.txt`: blocos por chunk, faixa de Y e Y
médio de cada minério original que os geradores do pack põem acima de 0 numa área pré-gerada de 121 chunks. Acima de
Y ≈ 20 a medição é direta; abaixo disso o Et Futurum já converte tudo para deepslate. O padrão de cada minério é a
densidade por camada do mod que mais o gera, aplicada à camada inteira (`bottom+0..-1`, escalada pelo piso); a soma de
todos os mods que geram o mesmo metal (o estanho vem de seis) saturaria a camada. Draconium fica nos 16 blocos acima
do piso, como o Draconic Evolution o põe junto à bedrock; âmbar, que o Thaumcraft põe raso, em −32..−1.

| minério (variante em deepslate) | mod de referência, blocos/chunk na faixa medida | padrão (veios por chunk, tamanho) |
|---|---|---|
| estanho | IC2, 36,6 em Y 20..39 | 27 × 8 |
| alumínio | Galacticraft, 36,4 em Y 20..44 | 21 × 8 |
| chumbo | Thermal Foundation, 12,0 em Y 20..34 | 12 × 8 |
| níquel | ElectriCraft, 19,5 em Y 20..48 | 10 × 8 |
| ósmio (deepslate do Mekanism) | Mekanism, 30,2 em Y 20..59 | 11 × 8 |
| prata | ReactorCraft, 8,6 em Y 20..39 | 6 × 8 |
| urânio | Big Reactors, 10,6 em Y 20..49 | 5 × 8 |
| platina, tório, tungstênio, titânio, zinco, magnésio | Industrial Upgrade, ~9 em Y 20..68 | 2,5–3 × 8 |
| certus / certus carregado | AE2, 13,8 / 1,2 em Y 20..69 | 10,6 / 1,2 × 4 |
| cinábrio, âmbar | Thaumcraft, 7,7 / 10,5 | 9 / 4,7 × 4 |
| infundidos (ar, fogo, água, terra, ordem, entropia) | Thaumcraft, 1,7–4,9 | 1,5–3,5 × 4 |
| vinteum, chimerite, blue topaz | Ars Magica 2, 5,6 / 14,4 / 5,3 | 8 / 10 / 8 × 4 |
| draconium | Draconic Evolution, 2 veios em Y 2..8 | 3 × 4, piso + 0..16 |

Os veios passam pelo `placeOre` do Below Core, de modo que estanho de qualquer mod vira o mesmo deepslate de estanho do
Et Futurum; o minério original escolhido pelo nome do dicionário é um que o registro do Et Futurum conhece. Tudo é
ajustável em `layer.packOres` + `layer.extraOres` e pelo multiplicador geral.

### 2.2 API de features para outros mods

`com.akashiic.vitagenesis.api` (o `-api.jar`) deixa outros mods registrarem features na decoração da camada
(`VitaGenesisAPI.registerFeature(id, version, Step, IDeepFeature)`, até o servidor iniciar). O motivo é a fidelidade: um
gerador separado do Below Core decora depois de todos os passos do VitaGenesis, e uma feature de minério com
`environment_scan` (o Allthemodium do Akashic ATM Family) encontraria glow lichen e cipós onde a 1.18, que põe os
minérios no passo 6 e as decorações no 7, ainda vê ar. Registrada, ela roda no seu passo, depois das features do
VitaGenesis desse passo e entre as outras pela ordem do id, com um `Random` próprio (seed, chunk e hash FNV-1a do id),
só nas dimensões do VitaGenesis e com a escrita só pelo `IDeepRegion`. Cada chamada passa por um invólucro que conta os
blocos colocados; uma exceção é registrada e a decoração segue. Os ids e versões entram no `version()` do gerador. O
self-test registra três features (uma em `UNDERGROUND_ORES`, uma que sempre falha em `UNDERGROUND_DECORATION`, uma em
`VEGETAL_DECORATION`) e confere a ordem em cada chunk, o isolamento da falha e a ausência no Nether.

## 3. Pilha de ruído (porte da 1.18)

`XoroshiroRandom` (Xoroshiro128++, `RandomSupport.upgradeSeedTo128bit`, fábrica posicional com `fromHashOf` por MD5 e
`at(x, y, z)` por `Mth.getSeed`), `ImprovedNoise`, `PerlinNoise` (inicialização moderna, `octave_<n>`), `NormalNoise`
(fator de entrada 1.0181268882175227, desvio-alvo 1/3) e a tabela de parâmetros do `NoiseData`. Cada ruído é
instanciado como no `RandomState`: `fromHashOf("minecraft:<nome>")` sobre a fábrica derivada da semente do mundo.

Não há um jar da 1.18 neste ambiente para comparar valor a valor. A fidelidade é sustentada pelo código portado linha a
linha e por propriedades medidas: desvio de 1/3 nos ruídos de muitas oitavas, máximo nunca excedido, uniformidade do
`nextInt` de Lemire, e as distribuições do §10.

### 3.1 Ruído do Nether (porte da 26.4.1)

O Nether novo (`nether/`) reproduz o terreno oficial da mesma semente, então tem a própria pilha em `nether/noise`: a
26.4 calcula em `float` e o Nether ainda usa o sorteio antigo (`legacy_random_source`), e a pilha acima é `double` com
Xoroshiro. `NetherNoises` junta tudo o que o terreno precisa de uma semente:

| peça | o que é |
|---|---|
| `LegacyRandom` | o gerador do `java.util.Random` sem estado atômico, com a fábrica posicional (`seedAt` + `setSeed` numa instância só, sem criar objeto por bloco) e a semente dos carvers |
| `FeatureRandom` | o sorteio das features: bits do Xoroshiro, contas do `java.util.Random` |
| `BlendedNoise` | `nether/base_3d_noise`, amostrado de uma vez num `SampleGrid`; onde o seletor está num dos extremos, as 16 oitavas do outro lado não são calculadas (o resultado é o mesmo) |
| `ColumnNoise` | os sete ruídos da superfície, a temperatura e a umidade, sempre em y = 0 |

**Paridade.** `tools/parity/parity.sh` baixa o servidor 26.4.1, chama as classes dele (sem abrir mundo) e grava em
`src/test/resources/parity` um hash por região; `NoiseParityTest` exige os mesmos bits. São 3 sementes e 5 lugares, até
a borda do mundo, com 1 993 590 valores em 261 regiões. Se algo diferir, `parity.sh --values` faz o teste dizer onde.
`terrain.txt` traz também a densidade final, os biomas (`biome` em células de 4 blocos, `zoomed_biome` por bloco, na
ordem nether_wastes, soul_sand_valley, crimson_forest, warped_forest, basalt_deltas) e os blocos de chunks inteiros
(`block`), para o terreno (§3.2). A densidade final só casa interpolando o chunk inteiro: no próprio jogo, um ponto
isolado arredonda diferente.

**Custo** medido fora do jogo, por chunk: 0,18 ms o ruído 3D (5 × 16 × 5), 0,24 ms os sete da superfície em todas as
colunas, menos de 0,02 ms o clima e o bedrock.

### 3.2 Terreno e biomas do Nether (porte da 26.4.1)

Ligado por padrão (`nether.enabled`). O Et Futurum Chrono (`NetherAPI`, por reflexão) entrega a dimensão ao VitaGenesis, e
o gerador da 1.7.10 não faz mais nada nela. Se faltar o Chrono, um dos biomas ou um dos blocos, o Nether fica como era e o
log diz por quê; é o que acontece também enquanto o Netherlicious estiver instalado.

| peça | o que é |
|---|---|
| `NetherBiomes` | `MultiNoiseBiomeSource` em células de 4 blocos e o `BiomeManager`, que entorta as bordas em 3D |
| `NetherDensity`, `NetherSurface`, `NetherCaves` | densidade final interpolada, `material_rule/nether` e `carver/nether_cave` |
| `NetherTerrainGenerator` | junta tudo num array de códigos (`NetherChunk`); não conhece o mundo, serve a qualquer thread |
| `ShapedTerrain` | o terreno de um mundo com a densidade dos fósseis (`NetherBeard`); guarda os últimos 64 chunks e é o que as estruturas consultam (`NetherTerrain`) |
| `NetherGenerator` | estende `ChunkProviderHell`, que outros mods procuram pela classe e pelo campo `genNetherBridge` |
| `NetherChunkManager` | o bioma por coluna, para o resto do jogo |
| `NetherEvents` | os eventos do gerador da vanilla, na ordem dela; o que um mod proibir vale para as features (§3.3) |

- **Regra de ouro.** É a terceira exceção acima de 0, só em chunks novos: um chunk novo do Nether é inteiro do
  VitaGenesis, e um que já existe não muda.
- **Um bioma por coluna.** A 1.7.10 não guarda biomas em 3D: o chunk grava o de y = 64. A superfície usa o de cada
  altura, como o jogo, então a diferença só aparece na borda, em poucos blocos.
- **Biomas gravados** por `Chunk.getBiomeGenForWorldCoords`, que pergunta ao manager e guarda a resposta. O
  `getBiomeArray` lança exceção com o EndlessIDs.
- **Eventos.** `InitNoiseField` não é disparado, porque o ruído que ele oferece não existe aqui. `ReplaceBiomeBlocks` vem
  com o terreno pronto. `Pre` e `Post` saem sempre em par, mesmo com erro no meio.
- **Blocos de wart no chão** das florestas existem na regra, mas o ruído quase nunca chega ao limite de 1,17: nenhum
  apareceu em 36 milhões de colunas amostradas. No jogo é igual.

**Paridade.** `TerrainParityTest` compara 600 chunks inteiros (3 sementes, 5 lugares até a borda do mundo; 19 660 800
blocos) com os que o `NoiseBasedChunkGenerator` da 26.4.1 gera, com cavernas e sem estruturas: nenhum bloco diferente.

**Custo** em Java 8, fora do jogo: 0,9 ms por chunk em média, p99 de 2,2 ms.

### 3.3 Features do Nether (porte da 26.4.1)

Tudo o que fica sobre o terreno dos cinco biomas: minérios, detritos antigos, glowstone, fogo, lava que escorre,
fungos gigantes, vinhas, plantas, cogumelos, pilares, colunas, deltas e manchas de basalto.

| peça | o que é |
|---|---|
| `feature/NetherFeatures` | `applyBiomeDecoration` sem as estruturas: a ordem, a semente de cada feature, onde ela tenta e em qual bioma |
| `feature/OreFeatures`, `BasaltFeatures`, `HugeFungus` | as features maiores |
| `feature/FeatureArea` | os 3 × 3 chunks em códigos (`FeatureBlocks`); lê um bloco só quando alguém pergunta e guarda o que mudou |
| `decor/NetherDecoration` | decide quando um chunk recebe as features e grava o resultado |
| `decor/LoadedChunks` | lê e escreve direto nas seções dos chunks carregados, sem avisar vizinhos |
| `decor/BlockLight` | a luz dos blocos em volta do chunk, de uma vez |
| `decor/ChunkMarks` | a marca de cada chunk, gravada no save (`vitagenesis:nether`) |

`feature` não conhece o jogo: é o que os testes comparam com a 26.4.1.

- **Quando.** As features alcançam os oito chunks em volta, e a 1.7.10 popula entre quatro. Um chunk recebe as suas
  quando os 3 × 3 estão carregados e as populações que constroem nele (a dele e as de −x, −z) terminaram. Em geral isso
  acontece no fim da população que completa o quadrado, dentro do mesmo passo do jogo. Se um vizinho foi descarregado
  antes, o chunk espera, também no save, e entra numa fila quando o vizinho volta do disco; a fila gasta até 5 ms por
  tick. Nenhuma feature carrega ou gera um chunk.
- **Regra de ouro.** Só um chunk com a marca muda. Os que existiam antes não a têm, mesmo ao lado de um novo.
- **O que não é do Nether da 26.4 fica.** Blocos de fortalezas, de outras estruturas e de outros mods nunca são
  trocados por uma feature. No jogo oficial, um pilar de basalto pode atravessar uma estrutura.
- **Luz.** A luz do chunk inteiro (o mar de lava também) é espalhada uma vez, depois das features. Por isso o gerador
  não chama mais `resetRelightChecks`, que faria o mesmo aos poucos perto dos jogadores. A borda do que está carregado
  fica sem a luz da lava até ganhar as features.
- **Striders.** Depois das features o Chrono põe os striders do chunk (`NetherAPI.spawnInNewChunk`, versão 2 da API), com a
  semente de decoração dele. É o `spawnOriginalMobs` do Nether: nos cinco biomas só o strider é criatura.
- **Clientes** que já têm um chunk vizinho recebem de novo só as seções que mudaram.
- **Eventos.** `NETHER_LAVA`, `FIRE`, `GLOWSTONE`, `SHROOM` e `QUARTZ` negados por outro mod valem para as features
  equivalentes daquele chunk.
- **Blocos desligados.** Sem `magma`, `ancient_debris` ou `nether_gold_ore` no Et Futurum, aparece um aviso no log e o
  bloco que seria trocado fica. Sem os blocos das florestas, o Nether novo não liga.
- **Diferenças que ficam.** A ponta de uma vinha guarda metade da idade, então a idade pode variar em 1. Onde as
  features de dois chunks se cruzam, o resultado depende de qual foi decorado antes; no jogo oficial também.
- **Fora de propósito.** `spring_lava` e os dois cogumelos normais estão nos biomas da 26.4, mas nunca colocam nada no
  Nether.

**Paridade.** `FeatureParityTest` compara 60 áreas de 6 × 6 chunks (3 sementes, 5 lugares até a borda do mundo), cada
uma com 4 × 4 decorados na mesma ordem: 960 chunks decorados, todos os blocos e idades de vinha iguais aos do
`applyBiomeDecoration` da 26.4.1. A referência (`tools/parity/FeatureReference.java`) dá ao jogo um `WorldGenLevel` que
só responde o que as features perguntam. No servidor, a fase `nether` do self-test refaz as mesmas áreas fora do jogo e
exige os mesmos blocos no mundo, e confere a luz de cada bloco.

**Custo** no servidor de teste (Java 21, 4 × 784 chunks), com a luz: 1,1 a 2,2 ms por chunk em média, p99 de 2,7 a
5,8 ms, máximo de 13,4 ms. A luz é cerca de 70 %. Com terreno e população, um chunk novo custa de 2,9 a 4,0 ms.

### 3.4 Terreno, biomas e decoração do End (porte da 26.4.1)

Ligado por padrão (`end.enabled`) desde 2026-12-28, depois dos testes no TEOF 7.9 com Crucible e o cliente do pack.
O Et Futurum Chrono (`EndAPI`, por reflexão) registra os quatro biomas novos e entrega a dimensão. Se faltar o Chrono, um
dos biomas ou `endDimensionProvider`, o End fica como era e o log diz por quê.

| peça | o que é |
|---|---|
| `EndNoises` | o simplex antigo das ilhas (sorteio depois de 17 292 descartes) e o ruído 3D, da mesma semente |
| `EndDensity`, `EndTerrainGenerator` | a densidade final interpolada e a pedra do End de um chunk; não conhece o mundo, serve a qualquer thread |
| `EndBiomes` | `TheEndBiomeSource` (um bioma por chunk) e o `BiomeManager`, que entorta as bordas |
| `EndGenerator` | o gerador; responde às cidades (§8.12) sem criar chunk |
| `EndChunkManager` | o bioma por coluna, para o resto do jogo |
| `EndChunks` | a marca dos chunks novos, gravada neles |
| `EndFeatures` | as features na ordem e com os sorteios da 26.4.1; escreve por `EndArea` e não conhece o mundo |
| `EndDecoration` | quando cada chunk ganha as features, e a fila dos que esperam |
| `LoadedEnd` | o `EndArea` dos 3 × 3 chunks carregados |
| `EndFight` | a `EndFightAPI` do Chrono, por reflexão: pilares e portais |
| `EndLight` | a luz do que brilha num chunk novo: varas das cidades, portais de volta, o fogo dos pilares |

- **Regra de ouro.** Um chunk novo do End é inteiro do VitaGenesis, e um que já existe não muda. Não há passagem do terreno
  antigo para o novo: num End já explorado a divisa é um corte reto, por isso convém começar com um End vazio.
- **A classe do gerador** no mundo continua `ChunkProviderEFREnd`, do Chrono, que repassa tudo. O Akashic ATM Family
  procura por ela e pelo método `getIslandHeightValue` para pôr o unobtainium.
- **Decoração.** As features da 26.4.1 alcançam os 3 × 3 chunks em volta, e a 1.7.10 povoa de 2 × 2. O chunk ganha as suas
  quando os 3 × 3 estão carregados e povoados; até lá fica com a marca `vitagenesis:endBare`, também no disco. Nenhuma
  feature carrega nem gera chunk. Quem espera por um chunk que volta do disco entra numa fila de até 5 ms por tick.
- **O que uma feature não troca:** bloco de cidade ou de outro mod, e nada num chunk sem a marca do gerador. A coluna do
  coro para ali; o portal de volta que cortaria uma cidade não nasce (na 26.4.1 ele corta a cidade).
- **A ilha central** tem os dez pilares da semente, nos lugares da 26.4.1, postos pelo Chrono (`EndFightAPI.placeSpike`). O
  dragão é da luta do Chrono; com ela desligada nasce o da 1.7.10. Os eventos de minério da 1.7.10 continuam, para os
  outros mods.
- **Waystone.** O mod Waystones põe a do End no fim de `WorldGenSpikes.generate`. O gerador chama esse método acima do topo
  do mundo, onde nenhum bloco cabe, e descarta o cristal que sobra.
- **A plataforma de chegada** nasce com o chunk dela, e a cada viagem o `Teleporter` da 1.7.10 a refaz no mesmo lugar.
- **Mobs.** Os biomas novos têm a mesma lista do bioma do End, com o que outros mods puseram só nela.
- **Luz.** O mundo só ilumina um bloco com tudo carregado a 17 blocos dele. O chunk com varas do End espera pelos 5 × 5 em
  volta, também depois de reiniciar, e as seções são reenviadas a quem já as tem.

**Paridade.** `tools/parity/EndReference.java` chama as classes do servidor 26.4.1, e `EndParityTest` compara 1 536 chunks
inteiros (3 sementes, 8 lugares, também em coordenadas negativas), com ilhas, biomas, alturas e densidade: tudo igual.

`EndFeaturesParityTest` faz o mesmo com a decoração: 150 áreas de 2 × 2 chunks (3 sementes, também a 3,7 milhões de blocos
do centro), com ilhas pequenas, coro, portais e plataforma. Os pilares são do Chrono, e o self-test os compara com a lista
que `tools/parity/EndDecorationReference.java` mostra.

**Custo** no TEOF 7.9, medido com `netherbench` (semente 1): 2,51 ms por chunk com todos os mods, dos quais 0,77 do terreno;
as ilhas do Chrono levam 2,32. A decoração soma 0,12 ms por chunk (p99 4,2, máximo 12,3: os pilares), medida no
self-test com o mesmo pack no Crucible.

## 4. Cavernas por ruído

`CaveNoise.base` é o ramo `underground` do roteador da 1.18: `cheese` (camadas, `cave_cheese`), entradas
(`cave_entrance` + espaguete 3D com raridade "weird scaled"), espaguete 2D (elevação e espessura moduladas), rugosidade
e pilares, com o *slide* do fundo. Depois vêm a interpolação trilinear numa grade de 4×8×4 blocos alinhada ao piso, o
`postProcess` (×0,64 e *squeeze*) e o mínimo com o *noodle* (quatro entradas interpoladas em separado).

### 4.1 O que é dobrado

Abaixo de 0 a densidade do terreno (`sloped_cheese`) é sempre muito maior que 1,5625. O roteador sempre escolhe o ramo
`underground`, e o termo `clamp(1,5 − 0,64·sloped_cheese, 0, 0,5)` do queijo vale 0. As duas simplificações são exatas
nesta faixa.

### 4.2 Âncoras verticais com piso variável

Em −64 as funções são as da 1.18. Para outros pisos, tudo o que a 1.18 ancora no fundo do mundo acompanha o piso por
`yRel = y − (minY + 64)`, enquanto os ruídos continuam amostrados nas coordenadas reais:

- *slide* do fundo (24 blocos);
- faixa do *noodle* (−60);
- gradiente do espaguete 2D;
- lava global (piso + 10);
- lava dos carvers (piso + 8);
- início dos carvers (piso + 8);
- faixa dos veios (piso + 4).

O gradiente das entradas (−10..30) é da superfície e fica absoluto. Com −128 a camada inteira tem cavernas e o perfil
do fundo desce junto (§10).

### 4.3 Aquíferos

Porte do `NoiseBasedAquifer`: centros numa grade de 16×12×16 deslocados aleatoriamente, os três mais próximos,
similaridade, barreira com ruído e pressão, nível aleatório por célula de 16×40×16, aquíferos de lava abaixo de −10 e
lava global abaixo de piso + 10.

A única mudança: o nível preliminar da superfície é a constante 64. Abaixo de 0 nenhuma célula está a menos de 12
blocos dela, e o mundo de cima (1.7.10) não é lido; isso também mantém o estágio restrito ao próprio chunk.

### 4.4 Fechamento sob Y 0 (selo e esmaecimento)

`seal` camadas logo abaixo de 0 ficam sempre sólidas (padrão 4). O valor 4 vem do fogo da 1.7.10: o
`BlockFire.updateTick` acende ar até 4 blocos acima **sem checar obstrução**. O bloco aberto mais alto é `−2 − seal`
(medido de −16 a −512, `seal` de 1 a 16): com 4 camadas, fogo nas cavernas (lava junto de vinhas, musgo, azaleia)
chega no máximo a Y −2 e nunca alcança o mundo de cima. O mínimo aceito é 3 (fogo até Y −1). A lava só acende fogo para
cima até achar um bloco sólido. Nos `fade` blocos de baixo do selo (padrão 8), a
densidade recebe `0,5·t²`, acima do menor valor que o roteador produz (o *squeeze* fica em ±0,458), e os elipsoides dos
carvers encolhem na mesma proporção. As cavernas se fecham pelo contorno do ruído, sem teto plano em Y −1.

## 5. Carvers

Porte do `CaveWorldCarver` com `cave` (probabilidade 0,15, Y de piso + 8 a 180) e `cave_extra_underground` (0,07, até
47). As partidas vêm de todos os chunks num raio de 8, com `setLargeFeatureSeed(seed + índice, x, z)`, e os túneis têm
a mesma sequência de RNG da 1.18 (seno por tabela, como o `Mth` dela). O cânion começa em Y 10..67 e fica acima da
camada: não foi portado.

Túneis iniciados acima da camada são percorridos e recortados, como o fundo de um mundo 1.18. Uma partida que não
consegue descer até o teto (o túnel anda no máximo um bloco por passo) é pulada depois de consumir os mesmos sorteios.
Como na 1.18, os carvers não substituem bedrock nem fluidos, e o aquífero decide a substância de cada bloco escavado.

## 6. Veios de ferro

Porte do `OreVeinifier`: *toggle* e cristas interpolados, solidez 0,7, riqueza, `ore_gap`, 2% de blocos brutos.
Abaixo de 0 só existe o veio de ferro (o de cobre vive em Y 0..50). A faixa é `minY + 4..−8`, e com −64 fica a
−60..−8 da 1.18. Blocos: deepslate iron ore, raw iron block (`raw_ore_block:1`) e tufo do EFR. Os veios são raros e
grandes, como na 1.18: o fator de borda eleva o limiar em quase toda a faixa.

## 7. Biomas de caverna

Na 1.18 as cavernas verdejantes exigem umidade (`vegetation`) ≥ 0,7 e as de gotejamento continentalidade ≥ 0,8. Abaixo
de 0 a profundidade cai na faixa dos dois biomas, então a escolha depende só de x e z. Os ruídos climáticos são os da
1.18, com `shift`.

Medido com o porte fiel:

| ruído | desvio | o que isso dá |
|---|---|---|
| `vegetation` | 0,247 (as oitavas zeradas no fim reduzem o desvio) | umidade ≥ 0,7 em só **~0,2%** das colunas |
| `continentalness` | 0,377 | gotejamento em **~1,8%** das colunas |

Na 1.18 essa umidade é a mesma da superfície: as cavernas verdejantes ficam debaixo de terra úmida. Aqui a superfície
é 1.7.10 e guarda a umidade no `rainfall` do bioma, que entra na umidade com peso `lushRainfallWeight` (padrão 1,0):

| superfície | colunas com cavernas verdejantes |
|---|---|
| selva, pântano (0,9) | ~11% |
| floresta (0,8) | ~5% |
| planície (0,4) | ~0,03% |
| deserto (0) | 0% |

O gotejamento fica com o limiar fiel da 1.18 (só ruído), configurável.

**Enxofre e gelo (26.x, Et Futurum Chrono).** Na versão nova esses biomas não têm um limiar: cada um é um ponto no
espaço climático (temperatura, umidade, erosão, continentalidade, estranheza) e ganha onde é o mais próximo. Sem os
outros biomas da 26.x para competir, o porte usa a distância até as faixas do bioma, menor que `sulfurCaveReach` /
`iceCaveReach`. Só tomam colunas que não são verdejantes nem de gotejamento, então não movem essas duas.

| | colunas |
|---|---|
| enxofre, alcance 0,25 (padrão) | ~0,7% |
| enxofre, alcance 0,30 / 0 | ~1,1% / ~0,03% |
| gelo, sob bioma nevado | ~4,5% |
| gelo, sob bioma frio intermediário | ~2,1% |
| gelo, sem o peso da temperatura | ~0,6% |

Como na terra úmida das verdejantes, a temperatura do bioma 1.7.10 de cima entra na conta do gelo
(`iceCaveTemperatureWeight`): cavernas de gelo ficam debaixo de terra gelada.

## 8. Recursos de caverna

Ordem dos passos da 1.18. Cada recurso usa sua própria colocação da 1.18 (contagem, quadrado, faixa de altura,
varredura de ambiente, deslocamento aleatório, filtro de bioma) e um `Random` próprio semeado por (semente, chunk,
recurso). O resultado não depende da ordem de decoração. As alturas de `uniform(bottom, top)` acima do teto das
cavernas são sorteadas e descartadas (pertencem aos geradores 1.7.10), e as contagens são escaladas para pisos
diferentes de −64, como o Below Core faz com os minérios.

| passo | recurso (configuração 1.18) | adaptação |
|---|---|---|
| LOCAL_MODIFICATIONS | `amethyst_geode` (1/24) | só geodos inteiros sob o teto; `fastInvSqrt` da 1.18 molda as camadas; brotos com metas do EFR (`face + 6·estágio`) |
| | `large_dripstone` (gotejamento) | com vento; só em ar, água ou lava |
| UNDERGROUND_STRUCTURES | `monster_room_deep` (4 tentativas) | mobs e loot do pack via `DungeonHooks`/`ChestGenHooks`; baú virado para fora da parede |
| UNDERGROUND_ORES | `underwater_magma` | os minérios são do Below Core |
| | `ore_clay` (cavernas verdejantes: 46, `uniform(bottom, 256)`, tamanho 33) | pelo `IDeepRegion.placeBlob` do Below Core (o mesmo `OreFeature` dos minérios dele), filtro de bioma na origem |
| UNDERGROUND_DECORATION | `glow_lichen` | busca de até 20 blocos (a intenção do `searchRange`; a 1.18.2 retesta o vizinho, versões seguintes andam); faces no TileEntity do EFR (`State`, bit `1 << ForgeDirection`); o espalhamento vira uma segunda face no mesmo bloco |
| | `dripstone_cluster`, `pointed_dripstone` | metas do EFR: 0..4 para baixo (ponta, frustum, meio, base, fusão), 5..9 para cima, pela mesma regra do `setState` do EFR (base só com 4+ de altura), para uma atualização de vizinho não trocar a textura (salvo pontas que se encontram sem fusão, metade delas na 1.18, que o EFR funde); sem waterlogging no EFR, só em ar |
| FLUID_SPRINGS | `spring_water`, `spring_lava` | a fonte começa a escorrer no `onLit` (§9) |
| VEGETAL_DECORATION | musgo no teto com cipós, `cave_vines`, `lush_caves_clay`, musgo no chão com vegetação, `vines` | comprimentos dos cipós como os `WeightedListInt` da 1.18 (0..19 ×2, 0..2 ×3, 0..6 ×10; no musgo 0..3 ×5, 1..7 ×1), sempre com um bloco livre embaixo; glow berries em 1/5; `MaxLength` do cipó = comprimento + o que a idade 23..25 de 25 deixa crescer; com o Et Futurum Chrono, dripleaf pequena e grande na argila e `spore_blossom` no teto; a azaleia enraizada cresce na superfície e fica fora |

Fora: Ancient City, Deep Dark, raízes pendentes / terra enraizada, axolotl, glow squid.

Uma coluna de dripstone (ou de enxofre, ou de gelo) é cortada na altura de ar livre que há, então sempre termina em
ponta. Antes, numa caverna meio inundada, ela podia acabar num trecho sem ponta encostado na água.

### 8.1 Cavernas de enxofre e de gelo

Porte dos dados e do código da 26.4.1, só com o Et Futurum Chrono (`CaveBlocks` as desliga se faltar um bloco). O
`version()` do gerador só muda quando estão ativas, então um servidor com o Et Futurum Requiem não vê aviso.

| parte | o que faz |
|---|---|
| `CaveBands` | a rocha da coluna, logo depois do estágio de terreno: enxofre e cinábrio, ou gelo compactado e calcita, em faixas do ruído de gradiente de cada bioma |
| `Speleothem` | o antigo `Dripstone`, uma instância por material: `sulfur_spike(_cluster)`, `large_icicle`, `icicle_cluster` |
| `SulfurPool` | `sulfur_pool`: lago raso com potent sulfur no fundo |
| `IceCaves` | neve, ice crystal e fendas com brittle ice |
| `IceCaveOres` | `ice_cave_ore_*`: minério não nasce em gelo, então cada veio leva antes um bolsão de rocha |

Diferença de propósito: na 26.x a camada de neve pode ficar sobre gelo compactado; na 1.7.10 não pode, e ela só nasce
onde ficaria de pé.

### 8.2 Plantas de superfície

`SurfacePlants` é um `IWorldGenerator` comum (peso 100, depois das árvores do Et Futurum, peso 0), nas dimensões de
`layer.dimensions`. A decoração de um chunk avança 8 blocos sobre três vizinhos, que podem ser antigos. Por isso o
estágio de terreno grava uma marca (`N`, nos dados do VitaGenesis no Below Core) em cada chunk que não é de retrogen, e
toda escrita confere a marca do chunk de destino. Sem marca, nada muda. O `Random` é próprio, então os geradores
seguintes sorteiam o mesmo que antes.

Num chunk do relevo novo (§8.11), as plantas são as da 26.4.1 e o `SurfacePlants` não escreve nada.

As pale oaks e poplars são achadas pelo tronco na área que acabou de ser decorada. Um disco de areia do chunk seguinte
pode trocar o chão embaixo de uma planta, como faz com as flores do próprio jogo; ela cai na próxima atualização.

### 8.3 Oceanos

`OceanLife` é outro `IWorldGenerator` (peso 110), com a mesma marca de chunk novo (`NewChunks`, `PopulatedArea`) e
`Random` próprio. As features são portes da 26.4 (`coral_tree`, `coral_claw`, o cuboide do cogumelo, `block_column` da
alga, `seagrass_*`, `sea_pickle`), com as contagens de cada bioma em `OceanClimate.Sea`. O ruído que conta alga e
corais tem a mesma semente fixa da vanilla (2345).

| escolha | motivo |
|---|---|
| tipo de oceano pelo ruído de temperatura da 1.18, com os limites do `OverworldBiomeBuilder` | a 1.7.10 só tem oceano e oceano profundo; o bioma não muda, então nada que dependa dele muda |
| oceano congelado da 1.18 conta como frio | a água da 1.7.10 não congela ali, e a 1.18 não tem plantas nele |
| oceano de outro mod com `HOT` é quente; bioma com `SNOWY` não recebe nada | respeita o bioma de quem o fez |
| cascalho e terra do fundo só viram areia se houver algo sólido embaixo | areia cairia numa caverna |
| alga nasce com o crescimento encerrado | na 26.4 a gerada cresce só mais 2 a 5 blocos; sem isso ela iria até a superfície |

A água dentro dos corais é pedida ao `CompatWater.fillWater` do Chrono (por `MethodHandle`: o Chrono só é conhecido em
tempo de execução). A luz dos pepinos-do-mar não se espalha durante a população, porque o `World` desiste quando falta
um chunk em volta; o chunk ganha a marca `P`, e o `onLit` espalha a luz depois.

O clima da terra continua o da 1.7.10, então um recife pode ficar perto de uma costa fria. Icebergs, ruínas,
naufrágios e peixes não são gerados. Num chunk do relevo novo o `OceanLife` não escreve nada: alga, erva-marinha, corais e
pepinos-do-mar vêm do §8.11.

### 8.4 Deep Dark

O Deep Dark é escolhido por coluna, depois de gotejamento e verdejante, com os limites da 26.4: erosão < −0,225 e
continentalidade > −0,11. Ele não tem aquíferos (nível da água abaixo do mundo). As manchas de sculk usam o porte do
`SculkSpreader` de geração (`SculkSpread`).

### 8.5 Estruturas

Pacote `structure`. As peças, pools, processadores e loot tables são lidos dos arquivos do jogo 26.4.1 (`GameData`),
que não são redistribuídos: o servidor baixa o jar da Mojang uma vez, confere o SHA-1 e guarda só o necessário.

| parte | classe |
|---|---|
| encaixe das peças (`JigsawPlacement`), apelidos de pool | `JigsawAssembler`, `PoolAliases` |
| planta da mansão (código, não dados) | `Mansion` |
| ruínas oceânicas, iglu, tesouro e fóssil (código, não dados) | `OceanRuins`, `Igloo`, `SmallStructures` |
| blocos novos → bloco e metadata da 1.7.10 | `LegacyBlocks`, `LegacyItems` |
| dados de tile entity, baús, criaturas | `BlockWriter`, `Loot` |
| posição (`random_spread`) | `StructureGrid` |
| terreno em volta das peças do fundo (`Beardifier`) | `Beard` |

| escolha | motivo |
|---|---|
| fundo: planejada por semente, cada chunk escreve só a sua parte pela API do Below Core | não depende da ordem dos chunks; vale também no retrogen |
| superfície e Nether: decidida quando o primeiro chunk da caixa nasce, recusada se algum já existia, decisão salva em `vitagenesis_structures` | regra de ouro: nada em Y ≥ 0 muda num chunk que já existe, e nada de meia estrutura |
| superfície escreve no chunk antes da população, direto nas seções | nenhum vizinho é carregado; a luz do céu é refeita no próprio chunk |
| o servidor para se faltarem os arquivos | gerar sem eles perderia as estruturas daqueles chunks para sempre |
| posto em terreno com até 6 blocos de desnível e rampa em volta | a superfície é a da 1.7.10, sem densidade para o `beard_thin` |
| acampamento com a mesma rampa; leito de rio erguido acima do mar ganha o chão do bioma | idem |
| ruínas de trilha: o vão em volta das peças é preenchido com pedra e terra | idem, para o `bury` |
| vilas novas e antigas dividem a mesma grade, sorteio por lugar (`SharedVillages` no lugar do `MapGenVillage`) | as casas de outros mods só existem nas vilas antigas |
| `StructureGrid.of(World)` sorteia os lugares das vilas e dos templos da 1.7.10 com a classe do `World.rand` | o Crucible troca o `java.util.Random` por outro, e a mesma semente dá outros lugares; em terreno da 26.4 os sorteios são sempre os do `java.util.Random` |
| o sorteio não pergunta pelo terreno | é feito enquanto o próprio terreno é gerado |
| aldeão nasce sem emprego e com profissão sorteada | com os empregos do Chrono ele pega o bloco de trabalho da vila; sem eles, fica com a profissão |
| árvores, plantas e montes sorteados pela posição (`Features`) | cada chunk escreve a sua parte da mesma árvore |
| tesouro e fóssil ficam dentro de um chunk só | nascem em qualquer chunk novo, sem depender dos vizinhos |
| o bloco suspeito sorteado (`capped`) depende só da posição da peça | cada chunk escreve a sua parte e chega ao mesmo sorteio |

Diferenças da 26.4: o spawner de desafio do Chrono tem uma configuração só, então as câmaras usam a normal também no
modo sinistro; na 1.7.10 o cubo de enxofre é do tipo monstro e não aparece no pacífico; os biomas da superfície são
os da 1.7.10; as árvores grandes, as de cerejeira e
de carvalho pálido e o bambu dos acampamentos não são plantados.

**Loot.** `Loot` sorteia as tabelas da 26.4 como ela: rolagens inteiras com a mesma chance para cada número, modificadores do
item e do grupo (a poção de respiração do tesouro enterrado). `Enchanting` escolhe os encantamentos com os custos, pesos,
itens e exclusões da 26.4, sem os da 1.7.10: enxadas também são encantadas, e o loot traz remendo, passos gelados e
maldições, que nenhuma mesa dá. Encantamentos de outros mods não entram nessas tabelas. Conferido sorteando as 73 tabelas
20 mil vezes no jogo contra um cálculo à parte com os arquivos oficiais: nenhuma diferença além do acaso.

**Mapas de exploração.** O item, o desenho e as trocas são do Chrono (`ExplorationMapAPI`). `Loot` cria o mapa sem destino, com o
que a função `exploration_map` pede, e o Chrono pergunta a `ExplorationMaps` quando alguém abre o baú ou o cartógrafo
passa a vendê-lo, como a 26.4.

| escolha | motivo |
|---|---|
| a busca segue os anéis da grade, e a primeira do anel vence (`findNearestMapStructure`) | é a regra da 26.4, mesmo que outra esteja um pouco mais perto |
| nenhum chunk é gerado: o plano da estrutura já diz se ela nasce | 163 ms no pior dos 22 destinos do teste |
| o destino vira uma marca em `vitagenesis_maps` | faz o papel do `skip_existing_chunks`: dois mapas não levam ao mesmo lugar, e o mapa de um acampamento não leva a ele mesmo |
| a vila da 1.7.10 também serve de destino, pelo bioma | um em cada cinco lugares é dela (`villageShare`) |
| as tags `on_*_maps` estão no código | não estão entre os arquivos que os servidores já guardaram, e exigi-las impediria um servidor sem internet de abrir |
| monumentos e naufrágios não são procurados aqui | quem os gera é o Chrono, que acha os monumentos |

### 8.6 Estruturas do Nether

Fortaleza, bastião, portal em ruínas e fóssil nascem onde e como a 26.4.1 os faz com a mesma semente. O gerador do
Nether entrega o terreno por `NetherTerrain` (bioma da célula de ruído, coluna sem superfície nem cavernas, chunk
pronto) e recebe de `NetherStructures` o gerador de fortalezas e o `NetherBeard`, a densidade que os fósseis somam ao
terreno (§3.2, `ShapedTerrain`). Sem um `NetherTerrain` (o Nether da 1.7.10 ou de outro mod), `ProvidedTerrain` lê o terreno de chunks que o
gerador do mundo faz e que são descartados.

| parte | classe |
|---|---|
| lugares (`nether_complexes` 27/4, `ruined_portals` 40/15, `nether_fossils` 2/1) e sorteio fortaleza 2 : bastião 3 | `StructureKind`, `SurfaceStructures` |
| fortaleza | `Fortresses` |
| portal em ruínas | `NetherPortal`, `RecordedLevel` |
| fóssil | `SmallStructures`, `NetherBeard` |
| conquistas de entrar no bastião e de abrir um baú dele (`AdvancementAPI` do Chrono) | `StructureVisits` |

| escolha | motivo |
|---|---|
| `Fortresses` estende o `MapGenNetherBridge` e usa as peças da 1.7.10 | a planta não mudou desde então: com o sorteio da 26.4 sai a mesma; o `Fortress.dat` e as consultas de outros mods seguem valendo |
| a fortaleza é construída na decoração, chunk por chunk, entre os deltas e os minérios (`NetherDecoration.Fortresses`) | é a ordem da 26.4; antes, na população, os pilares ficavam prontos antes das colunas de basalto e as atravessavam |
| as consultas da fortaleza olham só as células da grade perto da posição | são feitas a cada mob que tenta nascer; a 1.7.10 percorre todas as fortalezas já geradas |
| fortaleza começada antes do VitaGenesis continua, e nada novo nasce por cima | nada de meia estrutura |
| o portal é montado inteiro de uma vez num nível virtual e cada chunk escreve a sua parte | os sorteios dele dependem dos blocos que encontra |
| no bastião nascem os mobs do bioma | `spawn_overrides` vazio na 26.4.1 |

Diferenças da 26.4: a 1.7.10 decide se o esqueleto da fortaleza é wither depois de nascer (4 em 5, os mesmos 8 : 2);
baú que um jogador põe dentro de um bastião também conta para a conquista de saquear.

`tools/parity/StructureReference.java` monta as quatro estruturas com as classes do servidor oficial, sobre um terreno
inventado, e o teste `NetherStructuresParityTest` compara: 225 chunks de cada uma em 3 sementes, 4 800 lugares por
grade e a densidade dos fósseis num chunk, tudo igual: os blocos de todas (nas propriedades que a 1.7.10 tem) e as caixas
das peças da fortaleza e do bastião. As peças de fortaleza são as da 1.7.10, rodando num mundo só de blocos
(`BlockWorld`), com o que `Fortresses.finish` corrige: a cerca que faltava num canto e o lado para onde os baús olham. O que
depende dos arquivos do jogo só roda depois de `tools/parity/parity.sh`.
A fase `nether-structures` do self-test acha as quatro no terreno novo e confere blocos, baús, spawners, mobs, conquistas
e `/locate`.

### 8.7 Superfície da 26.4 (porte da 26.4.1)

Pacote `overworld`, ligado por padrão desde 2026-12-27, depois dos testes no TEOF com Crucible (`overworld.enabled`). Vale para a dimensão 0, em mundo dos tipos padrão, biomas grandes e amplificado, com o
gerador e o `WorldChunkManager` originais, e só para chunks novos. Um chunk novo é gerado inteiro de uma vez, do piso ao
Y 255: não há selo nem emenda no Y 0, e as cavernas atravessam.

| Peça | Papel |
|---|---|
| `noise`, `biome`, `terrain` | o porte, sem classes do jogo: densidade, aquíferos, veios, biomas, superfície, cavernas e carvers |
| `OverworldGenerator` | estende `ChunkProviderGenerate`: põe os blocos, guarda o que é abaixo de 0 até o Below Core pedir, e herda estruturas (§8.10) e população da 1.7.10 com seus eventos |
| `OverworldChunkManager` | os biomas para o resto do jogo; pode ser chamado de qualquer thread |
| `WorldBiomes` | bioma da 26.4 para o bioma registrado (`OverworldAPI` do Chrono, por reflexão) e, sem ele, o antigo mais parecido |
| `ModBiomes` | biomas de outros mods |
| `OverworldGeneration` | troca o gerador ao carregar o mundo, e acorda os fluidos no `onLit` |

**Fidelidade.** Com o piso em −64, os blocos são os da 26.4.1, um por um (`OverworldParityTest`, 360 chunks em 3
sementes). Com piso mais baixo, tudo de Y 0 para cima continua igual, o que fica preso ao fundo (lava, piso, veios de
ferro) acompanha o piso, e carvers a mais preenchem o que passa de −64.

**Tipos de mundo** (`WorldShape`, 2026-12-28). Biomas grandes: clima, continentes e erosão usam os ruídos `_large` da
26.4, quatro vezes mais largos. Amplificado: as curvas de relevo da 26.4 com os valores mudados (as da costa ficam); lá as
montanhas somem perto do Y 320, e aqui perto do Y 256, porque um chunk da 1.7.10 não vai além. Nelas o topo do mundo ainda
é bioma de caverna, por isso o bioma da coluna vem de `Area.surface`. Nas mesmas sementes, o chão é o do servidor da
26.4.1 (`WorldShapeTest`). Num mundo plano o VitaGenesis não faz nada na dimensão 0 (`LayerConfig.covers`): nem camada
profunda, nem plantas, nem estruturas.

**Biomas de outros mods.** Regiões de uns 400 blocos sorteiam um bioma das listas do `BiomeManager` do clima, pelo peso, e
ele toma o lugar do bioma da 26.4 daquele clima, com o relevo da 26.4 e a superfície dele próprio (`genTerrainBlocks`).
Montanhas, praias, rios e oceanos ficam sem eles. O deserto e a savana não estão na lista do Forge (o jogo os soma em
`GenLayerBiome`), então o peso deles entra à parte. Quando dois biomas têm o mesmo número, vale o que o jogo guardou, e só
se ele também estiver numa das listas: senão um bioma de outra dimensão nasceria no mundo normal (aviso no log).

As Luminous Cliffs, a margem delas e o Rainbow Stream (ChromatiCraft) não estão nas listas: o DragonAPI os põe nas camadas
de bioma da 1.7.10. `DragonBiomes` pergunta a ele por reflexão, uma vez, e os coloca do mesmo jeito: o rio dentro da
Rainbow Forest, a margem na beira das Luminous Cliffs, e a mudança de relevo do próprio mod aplicada às colunas prontas.

**Testes no servidor** (2026-12-27; self-test `overworld*`, Java 21, piso −128): rocha e fluidos no lugar que o porte
manda, o mesmo depois de reiniciar, nenhum bloco mudado em chunks da 1.7.10 cercados por novos. O terreno custa 6 a 8 ms
por chunk dentro do jogo; no TEOF 7.9, o chunk inteiro, com todos os mods, 19 a 28 ms.

**No TEOF 7.9 com Crucible** (2026-12-27, mundo zerado, piso −128, todos os mods, as mesmas quatro áreas de 15 × 15 chunks):
25 ms por chunk com o relevo novo e 34 ms com o da 1.7.10; do relevo novo, 10 ms são o terreno e 2,4 ms as árvores e
plantas. As fases `overworld-light` e `overworld-light-old` do self-test fazem essa comparação, também da luz: sobra luz errada nos dois,
deixada por outros mods, e mais no relevo antigo (3 892 lugares claros demais contra 223). Por isso as fases `overworld` e
`overworld-plants` reprovam no pack em "blocks that shine", "plants that cannot stay" e "no light without a source".

**Crucible.** Ele embrulha o gerador (`NormalChunkGenerator`), e `OverworldGeneration` olha dentro do embrulho. Também nunca
grava os lugares das minas, então `StartPlans` aceita a falta desse arquivo.

**O que ainda é da 1.7.10:** os blocos de algumas estruturas. O subterrâneo é o do §8.9, as estruturas são as do §8.10 e as
árvores e plantas, as do §8.11.

**Limites conhecidos.** Para um chunk que ainda não existe, o `OverworldChunkManager` só sabe a altura aproximada do chão;
na divisa de dois biomas, menos de 1% das colunas pode sair com outro. O Below Core não tem luz do céu abaixo de 0:
uma caverna aberta para o céu fica escura dali para baixo.

**Ponto de nascimento.** Num mundo novo, `OverworldSpawn` repete a busca da 26.4.1: `SpawnClimate`
(`NoiseSpawnFinder`) escolhe, só pelo clima, um lugar perto do meio do mundo que seja terra firme e não seja vale, e o
primeiro chunk em espiral (raio 5) com uma coluna seca recebe o ponto. O terreno é só calculado, nenhum chunk é gerado.
A 1.7.10 gera chunks nessa busca, dentro do construtor do mundo, quando o servidor ainda não conhece mundo nenhum; no
TEOF, a torre de dados do ChromatiCraft com um livro do am2playground no baú derrubava o servidor ali. Diferença da
26.4.1: árvores e estruturas não contam como chão. O baú de bônus sai no primeiro tick do mundo. Um mod que
cancele `CreateSpawnPosition` continua escolhendo o ponto dele. `SpawnClimateTest` compara dez sementes com a oficial
(`tools/parity/SpawnReference.java`).

### 8.8 Passagem do terreno antigo para o novo (porte da 26.4.1)

Pacote `overworld/blend`, usado pelo `OverworldGenerator` (§8.7). É o `Blender`/`BlendingData` oficial: um chunk novo a até 7
chunks de um antigo recebe a altura dele, que se desfaz com a distância.

| Peça | Papel |
|---|---|
| `Blender` | por chunk novo: `alpha` e `offset` (altura, em 27 células de 4 blocos), `density` (2 células), `biome` e `blocksCarver` |
| `OldChunk` | por chunk antigo: altura, densidade e bioma das colunas da borda que olham para chunks novos; o terreno antigo é Y 0 a 255 |
| `SavedChunk`, `GroundBlocks` | lê blocos e biomas do NBT salvo (1.7.10, EndlessIDs e NotEnoughIDs) e diz o que é chão sem ter um mundo |
| `OldTerrain` | por mundo: acha os chunks antigos, com cache; nunca carrega nem altera um chunk |
| `ChunkStates` | o que se sabe de cada chunk, em `data/vitagenesis_terrain` |

**Quem é antigo.** Todo chunk que existe sem a marca `vitagenesis:terrain` (raiz do NBT). A `N` de `NewChunks` não serve:
os chunks de relevo antigo feitos por versões anteriores do VitaGenesis também a têm. Para não ler todos os vizinhos,
`since.dat` guarda quando o mundo passou a ter terreno novo: o que foi salvo antes disso é antigo só pela data na tabela da
região. Os `r.X.Z.dat` guardam o resto e podem ser apagados (o NBT responde); **`since.dat` não**: sem ele tudo o que existe
passa a contar como antigo.

**Ligação com o gerador.** `OldTerrain.register()` uma vez no início, sempre; `OldTerrain.of(world)` antes do primeiro chunk
novo; `blender(x, z)` por chunk; `markNew(chunk)` em cada chunk novo. `alpha` e `offset` dependem do chunk que se está
gerando, também fora dele, então um cache de colunas não pode passar de um chunk para outro quando o `Blender` não é vazio.

**Diferenças para a 26.4.1**, de propósito:
- `blocksCarver` protege os 4 blocos junto do terreno antigo. A 26.4.1 inverteu esse filtro e só deixa cavernas ali.
- Na última coluna de um chunk (x ou z = 15) o jogo pega o bioma da borda oposta; aqui é o da própria coluna.
- O chão dos biomas de outros mods (`topBlock`) também conta como superfície.
- Fluidos da borda não são acordados (`generateBorderTicks`): a água poderia escorrer para dentro do chunk antigo.

Conferido em 336 casos bit a bit (`tools/parity/BlendReference.java`): borda reta, canto, ilhas, chunks soltos e buraco.
Num servidor de teste (Java 21, 1.600 chunks antigos), achar e misturar custa de 0,1 a 0,4 ms por chunk novo; ler um chunk
da região, 0,25 ms.

### 8.9 Subterrâneo do relevo novo (porte da 26.4.1)

Nos chunks do §8.7, tudo o que a 26.4 põe debaixo da terra, do piso ao topo: minérios e blobs, geodos, salas de monstros,
lagos de lava, nascentes, líquen, magma submerso, sculk e as cavernas de gotejamento, verdejantes, de enxofre e de gelo.

| peça (`feature`) | o que é |
|---|---|
| `UndergroundFeatures` | a lista das features na ordem do jogo, cada uma com o passo e o índice que semeiam o seu `Random`, onde tenta e em quais biomas |
| `OverworldOres`, `OreVein` | a tabela dos minérios e blobs, e o `OreFeature` sem limite de altura |
| `OverworldRegion` | 3 × 3 chunks do piso ao céu: abaixo de 0 escreve pelo Below Core; acima, direto nas seções, e só em chunks novos |
| `FaceGrowth`, `Lake`, `Speleothem`, `SculkSpread`... | as features, sorteio por sorteio; a camada profunda antiga usa as mesmas classes onde dá |
| `overworld/OverworldEvents` | nega na 1.7.10 o que passa a vir daqui |

- **Quando.** No `decorate` do Below Core, com os oito vizinhos já com terreno. Acima de 0 só mudam chunks com a marca de
  terreno novo: junto do mundo antigo, a parte de um veio que cairia num chunk antigo não é escrita.
- **Bioma por bloco.** As features perguntam o bioma do bloco, não da coluna (`IDeepContext.caveBiome(x, y, z)`).
- **Sem gerar em dobro.** Os eventos do Forge da 1.7.10 (lagos, masmorras, nascentes e minérios vanilla) são negados com a
  prioridade mais baixa. O que outro mod já tinha negado também não vem daqui. O Et Futurum Chrono é avisado por
  `OverworldAPI.setGenerated` (versão 2) e deixa de gerar faixa de deepslate, tufo, geodos, dripstone, líquen, fósseis, cobre
  e blobs nesse mundo; com o Et Futurum Requiem esse aviso não existe e a faixa de deepslate dele continua por cima.
- **Minérios de outros mods** continuam vindo deles, e os de `layer.ores` abaixo de 0 continuam vindo daqui.
- **Rubi do OreSpawn** (`LavaOres`): o mod só o põe debaixo de lava entre Y 6 e 50, e o mar de lava do Y 10 não existe
  mais. Sem ele aqui, debaixo da lava do fundo, não haveria nenhum no mundo novo.
- **`overworld.oldOres`.** Os minérios e blobs da 1.7.10 e do Et Futurum ficam de Y 0 para cima, e abaixo ficam os da
  camada profunda. O resto do subterrâneo é igual.
- **Outros pisos.** Os sorteios da 26.4 abaixo de 0 só valem com piso −64, sem multiplicador de minérios. Nos outros casos
  a lista de `layer` cuida do que é abaixo de 0 e esta tabela só escreve de Y 0 para cima, fora o que só nasce
  acima de 0 (granito, diorito, andesito, terra, carvão): as manchas dele continuam abaixo, como na 26.4. O que se sorteia do fundo para cima
  cai mais vezes, na medida da altura a mais, também o que é raro (salas de monstros, geodos, fósseis de baixo): a densidade
  por bloco é a da 26.4 em qualquer piso.
- **Luz.** As fontes acima de 0 ficam anotadas nos dados do chunk e são acesas no `onLit` (§9).

**Paridade.** `UndergroundParityTest` roda cada uma das 72 features sozinha, em até 12 chunks de 3 sementes, sobre o terreno
do porte, e exige os mesmos blocos da 26.4.1 (`tools/parity/CaveReference.java`). Ficam de fora da comparação, por não
existirem igual na 1.7.10: plantas em água (as dripleafs das poças nascem na margem seca, e uma estalagmite não sai de dentro da
poça), a camada de neve sobre gelo compactado, e a idade de cipós.

**Medido** no servidor de teste, com o Et Futurum Chrono e piso −64: em 150 chunks, diamante no máximo em Y 13, nenhuma das 857
fontes sem luz, nada muda ao reiniciar, e a decoração custa 3,4 ms por chunk em média (p99 de 19 ms). Com piso −128 são 5,2 ms
(p99 de 31 ms). Logo abaixo de Y 0 há alguns minérios em pedra comum: são veios dentro dos blobs de granito, diorito e
andesito que passam de 0, como no jogo.

**Fósseis, azaleia enraizada e nascente de enxofre enraizada** (`Fossil`, `RootSystem`). Usam os modelos do jogo, lidos do
arquivo que as estruturas já baixam (§8.5); sem ele, ou sem os blocos do Chrono, não nascem. A azaleia nasce no chão acima
de uma caverna verdejante e marca o lugar dela, com terra enraizada e raízes pendentes até o teto; a nascente faz o mesmo
sobre as cavernas de enxofre. `features.fossils` e `features.caveMarkers` desligam. Conferidos bloco a bloco com a
26.4.1: 23 fósseis, 7 azaleias e 2 nascentes.

### 8.10 Estruturas no relevo novo (porte da 26.4.1)

Num chunk novo do §8.7 as estruturas ficam onde a 26.4.1 as põe com a mesma semente, e o chão se molda a elas.

| Peça | Papel |
|---|---|
| `OverworldGround` | o que as estruturas perguntam ao gerador sem criar chunk: bioma, altura do chão (`BaseHeights`, o `getBaseHeight` do jogo) e se um chunk é antigo |
| `GroundStructures` | qual estrutura começa num chunk, com que peças e a que altura (`ChunkGenerator.tryGenerateStructure`) |
| `GroundBeard` | o `Beardifier`: `beard_thin`, `beard_box`, `bury` e `encapsulate` na densidade do terreno |
| `Strongholds`, `Mineshafts`, `Temples` | os geradores da 26.4 nas classes da 1.7.10, com os dados salvos que outros mods procuram |
| `SurfaceStructures.Building`, `DecorationLevel` | constroem a parte de um chunk na hora de cada passo da decoração |
| `GroundVillages` | as vilas da 1.7.10 que ficam com parte dos lugares (`villageShare`) |
| `StartPlans` | os planos desses geradores, sem nada no caminho de um chunk antigo |

- **Divisa com chunks antigos.** Um plano só depende da semente e de quais chunks são antigos, e isso nunca muda. Uma
  estrutura cuja caixa toque um chunk antigo não nasce, então nenhuma fica pela metade e nenhum chunk antigo muda. As
  da 1.7.10 que já existem em chunks antigos continuam no lado novo, como antes. As do fundo nascem também embaixo de
  chunks antigos, com o plano antigo ao lado deles.
- **Construídas na decoração.** Nada é escrito quando o chunk nasce. No `decorate` do Below Core cada chunk recebe a sua
  parte de cada estrutura, do piso ao céu, na ordem do jogo: lagos e geodos, tesouros, minas e ruínas de trilha, câmaras, masmorras,
  as da superfície pelo número delas no passo (`GameData.number`), minérios, cidades antigas e o resto. Assim um lago corta
  uma vila, ou não, como na 26.4. O sorteio é o do jogo (`FeatureRandom.setFeatureSeed`), partilhado pelas que têm o mesmo número;
  cada recipiente com loot gasta um `nextLong` (`WorldLevel.drawLoot`).
- **Alturas.** O que segue o chão (ruas, cercas do posto) usa as alturas do terreno antes das features, que o chunk guarda até
  os nove chunks em volta receberem as plantas (`TerrainColumns`): o gelo que um vizinho pronto pôs no mar não é chão.
- **Árvores, fardos e canteiros das peças** (`StructureFeatures`, `PoolFeatures`) são as features do §8.11. Podem sair do chunk
  em que a peça está. Uma rua sob folhas vira terra.
- **Água parada.** A água das peças de `jigsaw` fica como no arquivo até algo mudar ao lado; a das outras corre.
- **Areia e cascalho suspeitos** (`Processors.cap`): a escolha depende da semente do mundo e do canto da peça, não do chunk.
- **Plantas de outros mods** que nasceram antes, na população da 1.7.10, saem de dentro das salas
  (`StructureLevel.leave`: só troncos, folhas e plantas que a 26.4 não tem).
- **Peças desenhadas pelo jogo** (`MineshaftPiece`, `StrongholdPiece`, `TemplePiece`, `Monument`) são portes das da 26.4, com
  os blocos dela. Os baús de minas, fortalezas, pirâmides e templos usam `ChestGenHooks`, para ficar com o loot de outros mods.
- **Et Futurum Chrono.** `OverworldAPI` 3 avisa que portais, naufrágios e monumentos vêm daqui; atualizar os dois mods juntos.
- **Empate de biomas.** Quando dois biomas estão à mesma distância, a busca da 26.4 fica com o último que achou.
  O lugar das fortalezas depende disso (`OverworldGround.biome` com `last`).
- **Biomas de outros mods** não têm as estruturas do bioma que substituem; valem as listas da configuração. As que ficam
  no fundo (minas, cidade, câmaras, ruínas de trilha) não olham para eles. Mansões e cabanas de bruxa são raras e só têm
  um tipo de bioma: ficam se o bioma do outro mod também for floresta ou pântano (`BiomeDictionary`). Sem isso, no TEOF
  3 de 5 mansões sumiam e os mapas levavam a 9 mil blocos.
- **Outro mod** que troque o gerador de um tipo fica com ele, também na divisa; o log avisa.

**Paridade.** `GroundStructuresParityTest` compara com o gerador da 26.4.1 (`tools/parity/GroundReference.java`), em 3
sementes: alturas, vilas, postos, mansões, acampamentos, ruínas, iglus, tesouros, cidades, câmaras, minas e as 128
fortalezas, peça por peça; das pirâmides, templos, cabanas e tesouros, os lugares; das ruínas oceânicas e iglus, tudo
menos a altura, que o jogo só acha ao construir. O chão com o `Beardifier` é igual bloco a bloco em 189 chunks em volta
de estruturas. Sem os arquivos do jogo (`tools/parity/parity.sh`), como no CI, só as alturas são comparadas.

**Pirâmide do deserto.** `DesertPyramid` estende a da 1.7.10, então outros mods ainda a reconhecem e os baús ficam com
`PYRAMID_DESERT_CHEST` e o que eles põem ali. O resto é o da 26.4: terracota no lugar da lã, e a sala enterrada ao lado, com 5 a 7
blocos de areia suspeita (`archaeology/desert_pyramid`, pelas categorias de loot do Chrono). Num lugar conferido contra o
servidor oficial, 4373 de 4388 blocos são iguais; os outros 15 são sorteio (areia, areia suspeita e arenito do teto).

**Comparado com o servidor oficial**, semente 42, bloco a bloco dentro das peças (sem contar o que cresce depois): ruínas de
trilha, tesouro, acampamento nevado e o de bétulas idênticos; mansão com 37 de 106789 blocos diferentes; vilas com 0,02% a 0,5%.
Duas cópias da própria 26.4 diferem mais do que isso onde uma feature encosta em outro chunk (sculk, dripstone, árvores), porque lá
o resultado depende da ordem em que os chunks nascem.

**Diferenças que ficam.** Um em cada cinco lugares de vila é da 1.7.10 por padrão (`villageShare`). Um lago não nasce se cortaria uma
construção que já está lá; na 26.4 ele corta.

### 8.11 Árvores e plantas da superfície (porte da 26.4.1)

Pacotes `overworld/feature` (o porte, sem classes do jogo) e `overworld/decor` (o mundo). São as 109 features de vegetação,
discos, `ice_spike`, rochas da floresta, corais, neve e gelo que os 52 biomas da superfície usam, com a mesma
semente, ordem e sorteios da 26.4.1.

| Peça | Papel |
|---|---|
| `SurfaceFeatures` | a tabela: passo, índice, biomas e colocação de cada feature; `Group` diz que evento do Forge a proíbe |
| `Kinds`, `State`, `Traits`, `BlockRule` | os blocos da 26.4 com as propriedades, tags e regras de sobrevivência que as features consultam |
| `Trees`, `Plants`, `Step`, … | troncos, copas, raízes, decoradores e as outras features |
| `SurfaceArea` | os 3 × 3 chunks em volta, como a 26.4 os vê, com os mapas de altura dela |
| `SurfaceBlocks` | cada estado da 26.4 para bloco e metadata (`LegacyBlocks`), e o caminho de volta |
| `SurfaceDecoration`, `LoadedArea` | quando decorar, e a escrita direto nas seções |
| `AreaLight` | a luz do céu e dos blocos em volta de tudo que mudou, de uma vez |
| `ColumnHeights` | avisa o Below Core quando a altura de uma coluna muda: com camadas fora de 0..255 ele guarda alturas próprias, e o `heightMap` do chunk é só uma cópia. Sem o aviso, a conferência de luz do jogo clareia o chão debaixo das árvores novas. A API não tem uma chamada para isso; a classe usa o `generateSkylightMap` |
| `ChunkAnimals`, `AnimalPlacer` | os animais que vêm com o chunk |
| `OfficialDecorator` | o que sobra da decoração da 1.7.10: minérios e eventos |

**Quando.** Na 26.4 uma feature alcança os 3 × 3 chunks em volta; na 1.7.10 a população cai entre quatro. Um chunk novo guarda as
alturas do terreno e espera até os nove estarem carregados, os que constroem dentro dele estarem populados e o subterrâneo dele estar
pronto. Quase sempre isso acontece na própria população; senão ele entra numa fila de 5 ms por tick, e a espera sobrevive a um reinício.
Nenhum chunk é carregado nem gerado por causa disso. Dados no chunk (Below Core, `vitagenesis`): `H` alturas (vira `HP` quando decorado, e some quando os nove em volta estão), `U`
subterrâneo pronto, `X` o que outros mods proibiram.

**Animais do chunk novo.** `ChunkAnimals` é o `spawnMobsForChunkGeneration` da 26.4.1: mesma semente, mesmos sorteios, listas e
regras (bloco de baixo, luz, espaço). A 1.7.10 só pede chão firme, por isso nascia o triplo de animais, também em pedra e areia. O chunk
os recebe quando os 3 × 3 chunks em volta já têm as features, senão uma árvore do vizinho cresceria em cima deles; até lá ele
espera com a marca `A`, também salvo. Os animais de outros mods, que a lista do bioma traz, continuam nascendo pela regra da 1.7.10 e na mesma
quantidade. Medido em 84 áreas de 8 × 8 chunks de 3 sementes: 538 animais contra 521 no oficial, nos mesmos chunks; o resto são animais que
andaram e árvores que a ordem dos chunks muda.

**Outros mods.** `DecorateBiomeEvent` e `PopulateChunkEvent` continuam sendo disparados. Quem nega um tipo (árvores, flores, …) tira as
features daquele grupo no chunk. Bioma de outro mod é decorado por ele mesmo. Bloco que o porte não conhece nunca é trocado.

| escolha | motivo |
|---|---|
| planta que a 1.7.10 derrubaria no primeiro tick não é colocada (arbusto morto sobre grama, planta que perdeu o chão) | viraria item solto no chão |
| chunk antigo ao lado não recebe nada, mesmo que corte uma copa | regra de ouro |
| estado sem bloco na 1.7.10 nem no Chrono deixa o lugar como está | nada de bloco errado |
| abelhas entram no ninho pelo NBT, o creaking heart nasce com `natural` | é o que o Chrono lê |

**Fidelidade.** `SurfaceFeaturesTest` compara com o servidor oficial (`tools/parity/DecorationReference.java`) um lugar de cada um dos 52
biomas: todos os blocos iguais, propriedade por propriedade. No servidor de teste a fase `overworld-plants` visita um lugar de cada bioma e
exige que nenhum chunk fique sem plantas, que nenhuma planta caia e que não sobre luz sem fonte.

**Custo** no servidor de teste, com luz: média de 1,0 a 1,7 ms por chunk, p99 de 7 a 9 ms.

**Limites conhecidos.** Uma folha da 1.7.10 cai se estiver a mais de 4 blocos de um tronco (7 na 26.4), mas só é conferida quando alguém
quebra um tronco ou folha perto: cortar uma árvore grande derruba mais folhas do que lá. Lagos, geodos, líquen e plantas das cavernas são do
subterrâneo, não daqui.

**Icebergs e poço do deserto.** `Iceberg` (gelo compactado e azul), `BlueIce` e `DesertWell` são features como as outras, nos mesmos
sorteios da 26.4. O poço traz dois blocos de areia suspeita sob a água, com o loot de `archaeology/desert_well`; sem o Chrono, areia comum.

### 8.12 Cidades do End (porte da 26.4.1)

A cidade, as pontes, as torres e o navio nascem onde e como a 26.4.1 os faz com a mesma semente, só em chunks novos.

| Peça | Papel |
|---|---|
| `StructureKind.END_CITY` | a grade `end_cities` (20/11, triangular) |
| `EndCity` | a planta (`EndCityPieces`): torre, pontes, torre larga e no máximo um navio |
| `EndCityPiece` | um molde do jogo e os seus marcadores: baú com `end_city_treasure`, shulker e a moldura com a elytra |
| `EndTerrain`, `EndStructures` | o que o gerador do End responde: bioma e altura de uma coluna, sem criar chunk |
| `StructureVisits` | a conquista de entrar numa cidade: uma vez por segundo, se o jogador está na caixa de uma peça, chama `AdvancementAPI.award(jogador, "find_end_city")` do Chrono |
| `ChaosIslands` | as ilhas do Draconic Evolution, onde nenhuma cidade nasce |

- **Terreno.** O gerador do End (§3.4) entrega o seu `EndTerrain` por `EndStructures.terrain`, uma vez, antes do primeiro chunk. Sem ele
  (as ilhas do Chrono, ou o gerador de outro mod), a altura vem de chunks que o gerador do mundo faz e que são
  descartados, só a mais de 64 chunks do centro. No End da 1.7.10 sem ilhas externas nenhuma cidade nasce.
- **Quando.** A cidade é escrita quando o chunk entra no mundo, antes da população; coral e ilhas pequenas vêm depois e só
  ocupam o ar. A planta é decidida quando o primeiro chunk da caixa dela nasce, e é recusada se algum já existia.
- **Molduras e shulkers** são entidades: cada uma entra no chunk em que está, sem carregar o vizinho.
- **Draconic Evolution.** Ele constrói as ilhas do caos por cima do que houver. Uma cidade cuja caixa encoste numa delas não nasce.

**Paridade.** `tools/parity/EndCityReference.java` monta as cidades com as classes do servidor oficial, e
`EndCityParityTest` compara 225 chunks da grade em 3 sementes, com 108 cidades: lugares, caixas, blocos, baús com a
semente do saque, shulkers e molduras, tudo igual. Sem os arquivos do jogo, como no CI, os casos que dependem dos moldes são pulados.

**Diferenças que ficam.**
- No jogo oficial, um estandarte ou uma escada cuja parede fica num chunk que ainda não nasceu cai, e isso depende da ordem
  dos chunks. Aqui eles ficam sempre.
- Nas ilhas do Chrono as varas do End não têm luz logo depois de geradas; a 1.7.10 a refaz perto dos jogadores. No terreno
  do §3.4 têm.
- Os shulkers que nascem num vão de um bloco, sem espaço para abrir, se teleportam, como no jogo oficial (`canStayAt`).

## 9. Luz e fluidos

O terreno e a decoração escrevem sem luz: rodam com a vizinhança parcialmente carregada, onde o
`World.updateLightByType` vanilla desistiria em silêncio. A luz é a etapa do Below Core (API 3): depois do tick do
mundo, quando os 5×5 em volta de um chunk estão carregados e decorados, ele ilumina as fontes de luz do subsolo do
chunk (lava, líquen, glow berries, ametista, magma) pela regra do `World`, reenvia as seções e chama o `onLit` de cada
gerador que decorou o chunk. Daí em diante nenhuma decoração escreve no 3×3 em volta, e escritas pelo `World` atualizam
luz e vizinhos normalmente. Um chunk que descarrega antes disso fica com a luz pendente gravada e é iluminado numa
carga futura, inclusive depois de reiniciar o servidor. O self-test confere a luz do Below Core contra o motor
vanilla (recalcular células em volta das fontes não muda nenhum valor).

No `onLit`, fontes de água e lava paradas com ar ao lado ou embaixo recebem a notificação de vizinho que faz um fluido
parado escorrer no vanilla (`FluidActivation`). Isso cobre nascentes e bordas de aquíferos, como o *fluid tick* da
1.18. O `onLit` roda fora de qualquer carga de chunk, com o orçamento por tick do Below Core.

**Só chunks que o VitaGenesis decorou.** O Below Core chama os geradores registrados mesmo quando estão desligados na
configuração; por isso o `decorate` grava uma marca nos dados do gerador no chunk (`BellowAPI.getGeneratorData`), e o
`onLit` só ativa fluidos com ela. Um chunk decorado com o VitaGenesis desligado pode ter construções (fluidos parados
inclusive) e é deixado como está; o controle negativo do self-test (sem a marca) reprova.

## 10. Testes

**Unitários** (`./gradlew test`), sem Minecraft:
- Xoroshiro: determinismo e uniformidade;
- `NormalNoise`: desvio e máximo;
- seno por tabela;
- ruído do Nether: os mesmos bits da 26.4.1 (§3.1); terreno e biomas: os mesmos blocos (§3.2); features: os mesmos blocos (§3.3);
- estruturas do Nether: os mesmos lugares, peças e blocos da 26.4.1 (§8.6);
- estruturas do relevo novo: os mesmos lugares e peças, e o mesmo chão em volta (§8.10);
- terreno, biomas e decoração do End: os mesmos blocos (§3.4);
- cidades do End: os mesmos lugares, peças, blocos e conteúdo (§8.12);
- árvores e plantas da superfície: os mesmos blocos em cada bioma (§8.11);
- terreno: piso, selo e lava profunda em −64 e −128, volume de cavernas por faixa de Y;
- continuidade nas bordas, determinismo e custo;
- regressão do dimensionamento da grade do aquífero (reprova sem a correção: `ArrayIndexOutOfBounds`).

**Servidor** (`tools/selftest.sh <piso>`, servidor dedicado com Below Core + EFR em JVMs separadas):

1. `bootstrap`: Below Core desligado; a área A vira um mundo 1.7.10 sem subsolo ("pré-gerado").
2. `full`:
   - a área A é carregada do disco (retrogen) e a B é gerada nova;
   - o teste procura a área verdejante (C) e a de gotejamento (D) mais próximas;
   - em 81 chunks de cada área confere: todos decorados e iluminados, piso de bedrock intacto, selo sólido, volume
     de cavernas plausível, lava presente, toda fonte de luz com a própria luz;
   - reacende com o motor vanilla em volta de centenas de fontes e exige que nada mude;
   - exige que os recursos típicos de C e D apareçam;
   - com o Et Futurum Chrono, faz o mesmo numa área de enxofre (G) e numa de gelo (H);
   - manda uma atualização de vizinho a cada bloco que pode cair ou se soltar e exige que nenhum se perca;
   - procura as plantas de superfície em oito biomas e exige zero nos chunks que já existiam;
   - gera chunks novos em volta de um oceano quente do bootstrap e exige que ele não mude; confere os nove tipos de
     água, a luz dos pepinos-do-mar e, com um mod de água em blocos, a água nos corais; com `surface.oceans=false`,
     exige zero.
3. `reload`: uma JVM nova relê as quatro áreas e compara o checksum (blocos, metas, luz de bloco) e as marcas de luz.

4. `structures` (com o Et Futurum Chrono): num mundo novo, acha a estrutura mais próxima de cada tipo, gera em volta e
   confere blocos, tile entities, baús, criaturas e quem pode nascer ali. `tools/clienttest.sh structures` tira
   capturas de cada uma. No Crucible, `tools/crucibletest.sh` faz as quatro fases.
5. `nether` e `nether-reload` (com o Et Futurum Chrono): liga `nether.enabled`, gera em volta de cada um dos cinco
   biomas e exige os blocos e biomas do §3.2 com as features do §3.3 (fora das fortalezas), a luz de cada bloco,
   nenhum chunk carregado sem pedido, nada mudado num chunk que já existia, as criaturas das fortalezas e, numa JVM
   nova, tudo igual, com o chunk que esperava por um vizinho ganhando as features.
6. `end` e `end-reload` (com o Et Futurum Chrono e `endDimensionProvider`): liga `end.enabled`, gera em volta de cada um dos
   cinco biomas e exige os blocos, features e biomas do §3.4, os pilares com seus cristais, um portal de volta com destino e
   luz, nenhum chunk carregado sem pedido, um chunk antigo sem mudança, os mobs da ilha central nas externas e, numa JVM
   nova, tudo igual, com as features dos chunks que esperavam no disco. Também cresce uma flor do coro até ela morrer. `end-structures` confere as cidades nesse terreno, com a luz das varas do End, e outra vez
   depois de reiniciar.

| piso | volume de cavernas A / B / C / D | luz reacesa pelo motor vanilla | releitura |
|---|---|---|---|
| −64 | 3,2% / 10,8% / 3,6% / 11,9% | 0 de 25 110 células mudaram | idêntica, 324/324 marcas |
| −128 | 7,1% / 13,3% / 4,5% / 17,6% | 0 células mudaram | idêntica, 324/324 marcas |

A diferença entre as áreas é espacial (o ruído do queijo varia em escalas de centenas de blocos): o gerador puro, no
teste unitário, reproduz exatamente o volume das áreas A e B nas mesmas coordenadas. Com isso, o caminho de retrogen e
o de chunk novo são idênticos.

Em −64:
- área verdejante (chunk −96, −66): 6 725 blocos de musgo, 360 tapetes, 159 azaleias (52 floridas), 419 pontas de
  cipó com 632 trechos (~19% com berries), 3 710 de argila, capim e vinhas;
- área de gotejamento: 24 372 blocos de dripstone e milhares de pontas.

O self-test também prova as duas correções da revisão independente, e cada teste reprova com a correção desligada:
- um chunk com o 5×5 completo e o estágio de luz pendente fica sem luz enquanto um vizinho decorado está no disco, e
  acende quando esse vizinho volta;
- uma sala com água parada num chunk decorado sem o VitaGenesis continua igual depois do estágio de luz.

**Cliente headless** (`tools/clienttest.sh`, Xvfb + Mesa): um mundo singleplayer com a câmera dentro de uma caverna
verdejante e de uma de gotejamento. Cliente e servidor têm:
- os mesmos blocos (0 de 5 733 diferentes);
- a mesma luz de bloco: 0 e 15 de 5 733 células diferentes. A explicação mais provável para as 15 são fluidos
  escorrendo entre o snapshot e a leitura; não verifiquei a causa (tolerância de 1%);
- as mesmas faces de líquen (dados do TileEntity enviados com o chunk). Screenshots em
`run/client/screenshots/`, com luz natural e com visão noturna.

**Custo** por chunk medido no self-test (servidor dev, ~1 760 chunks):

| estágio | −64 | −128 |
|---|---|---|
| terreno | 2,56 ms | 4,08 ms |
| decoração | 0,85 ms | 1,30 ms |
| luz (inclui a checagem dos 5×5) | 0,40 ms | 0,75 ms |
| **total do VitaGenesis** | **≈ 3,8 ms** | **≈ 6,1 ms** |

Para comparação, o Below Core mediu ~11 ms por chunk de geração com a camada de −64. O estágio de terreno puro, no
teste unitário, custa ~3,0 ms em −64 e ~3,5 ms em −128.

**Linha de base do Nether** (`tools/netherbench.sh`, 2026-12-26; Forge puro reofuscado, Java 21.0.13, heap de 4 GB,
contêiner com 4 threads de um Xeon a 2,1 GHz; 3 sementes, 1 296 chunks cada). "Novo" é só o terreno do §3.2 com as
estruturas, sem a decoração:

| média (p99), ms | 1.7.10 | Netherlicious 3.2.8 | novo |
|---|---|---|---|
| terreno, por chunk | 2,26 (3,35) | 3,15 (7,66) | 1,44 (3,20) |
| população, por chunk | 1,60 (26,7) | 8,75 (64,9) | sem decoração |
| custo inteiro por chunk criado | 3,60 | 10,80 | 1,67 |
| cascatas por 100 chunks | 11,8 | 27,8 | 0 |
| 200 mobs, por tick | 4,4 | 4,5 | 5,4 (192 mobs) |
| tick com 10 jogadores voando | 125 (681) | 167 (1 532) | 115 (254) |

**Versão final do Nether** (2026-12-27, com decoração e estruturas; mesma máquina e método, 1 semente). Os números só
valem entre si, dentro de cada par:

| média (p99), ms | 1.7.10 | novo | TEOF 7.9 | TEOF com o novo |
|---|---|---|---|---|
| terreno, por chunk | 2,01 (2,74) | 1,34 (3,03) | 2,88 (5,59) | 1,67 (3,13) |
| população, por chunk | 1,38 (26,3) | 1,49 (4,66) | 12,19 (117) | 1,85 (5,25) |
| geradores dos outros mods | – | – | 7,17 (43,1) | 7,62 (58,3) |
| espera por chunk pedido | 3,47 | 2,73 | 18,05 | 9,89 |
| cascatas por 100 chunks | 10 | 0 | 23 | 10 (dos outros mods) |
| 200 mobs, Nether, por tick | 4,4 | 6,4 | 8,3 | 10,6 |
| tick com 10 jogadores voando | 114 (601) | 70 (306) | 283 (3 845) | 147 (1 722) |

O TEOF 7.9 tem o Netherlicious 3.2.8; "com o novo" está sem ele. As metas de terreno e população (≤ 4 ms, p99 ≤ 15 ms,
nenhum chunk carregado pelas nossas escritas) se cumprem. A de 200 mobs em 3 ms não, nem na 1.7.10 (4,4): o Nether
vazio já custa 1,2 ms e um mob simples ~16 µs, então 3 ms deixariam 9 µs por mob. Na mistura da 26.4, 108 dos 200 são
piglins e hoglins; as tarefas de IA deles são ~17% do tempo dos mobs, e o resto é movimento, colisão e física da
1.7.10. Repetições da mesma medição deram de 5,3 a 6,4 ms.

Os números só valem entre si: quem medir outra versão roda a linha de base de novo na mesma máquina.

## 11. Riscos abertos (beta)

- **Opções experimentais do EFR**: musgo/azaleia e dripstone são "experimentos". O próprio EFR avisa que podem mudar
  e até trocar IDs entre versões. Ligar exige a mesma configuração no servidor e nos clientes.
- **Fluidos**: a ativação de bordas pode criar cachoeiras e encontros de lava com água (obsidiana/pedregulho), como na
  1.18. Desligue com `features.flowingFluids` se preferir fluidos parados.
- **Fidelidade**: as distribuições conferem com a 1.18 pelo que se pode medir aqui. Não houve comparação bloco a bloco
  com um mundo 1.18 da mesma semente (não há jar da 1.18 no ambiente). O líquen usa a busca andando (1.19+).
- **Crucible**: o VitaGenesis não tem mixins nem acesso a plugins; tudo passa pela API do Below Core, já testada no
  Crucible de produção. O TEOF 7.9 inteiro foi testado no Crucible em 2026-12-27, com mundo zerado (§8.9); falta o
  servidor real, com os plugins dele.
- **Chunks na borda do que foi gerado** antes de instalar o VitaGenesis (terreno sem decoração) recebem os recursos
  sem as cavernas dele; os recursos se adaptam ao que encontram.

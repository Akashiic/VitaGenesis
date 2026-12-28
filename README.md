# VitaGenesis

Backport da geração de mundo do **Minecraft 1.18+** para o **Minecraft 1.7.10** (Forge 10.13.4.1614).

Esta primeira parte gera a camada profunda do [Below Core](https://github.com/Akashiic/BelowCore) (Y < 0) inteira,
como na 1.18: deepslate, piso de bedrock, minérios (também os de outros mods, em deepslate) e as **cavernas da 1.18**,
com os blocos do **Et Futurum Requiem**. O Below Core é o core e a API (armazenamento, luz, pacotes); o conteúdo é do
VitaGenesis. Em um mundo já explorado, cada chunk antigo recebe o subsolo e as
cavernas quando é carregado. **Nada acima de Y 0 muda num chunk que já existe**; só chunks novos ganham, na superfície,
as plantas, os oceanos e as estruturas das versões recentes (com o Et Futurum Chrono; `surface.plants`,
`surface.oceans` e `structures` desligam).

Status: **beta** (`0.1.0-beta.9`). Arquitetura, decisões e medições: [docs/DESIGN.md](docs/DESIGN.md).

## O que gera abaixo de Y 0

| | origem 1.18 | blocos |
|---|---|---|
| A camada: preenchimento e piso | `NOISE`, regra de superfície `bedrock_floor` | deepslate (EFR; pedra sem ele), bedrock em gradiente nos 5 blocos do piso |
| Minérios, tufo e cascalho | `UNDERGROUND_ORES` do overworld | variantes de deepslate do EFR (ferro, ouro, redstone, diamante, lápis, esmeralda nas montanhas, cobre) |
| Minérios de outros mods (configuráveis) | — | variantes de deepslate do EFR (`moddedDeepslateOres`): vinteum, chimerite, blue topaz, cinábrio, âmbar e infundidos do Thaumcraft, certus, draconium, estanho, prata, chumbo, níquel, alumínio, urânio, platina, tório, tungstênio, titânio, zinco, magnésio, ósmio |
| Cavernas por ruído: queijo (salões), espaguete 2D/3D, macarrão (noodle), pilares | `NoiseRouterData` | ar |
| Aquíferos: água e lava em níveis próprios, com barreiras; lava em tudo abaixo de piso + 10 | `NoiseBasedAquifer` | água, lava |
| Túneis e salas | `CaveWorldCarver` (`cave`, `cave_extra_underground`) | ar, lava |
| Veios de ferro | `OreVeinifier` | deepslate iron ore, raw iron block, tufo (EFR) |
| Geodos de ametista | `GeodeFeature` | ametista, ametista em brotamento, brotos e cristais, calcita, basalto liso (EFR) |
| Cavernas de gotejamento | `LargeDripstone`, `DripstoneCluster`, `PointedDripstone` | dripstone block, pointed dripstone (EFR) |
| Cavernas verdejantes | vegetation patches, `cave_vines`, `vines`, `ore_clay` | musgo, tapete de musgo, azaleia (e florida), cipós com glow berries (EFR); argila, água, capim, vinhas; dripleaf pequena e grande e spore blossom¹ |
| Cavernas de enxofre (26.x)¹ | `sulfur_caves`: faixas de superfície, `sulfur_pool`, `sulfur_spike`, `sulfur_spike_cluster` | enxofre, cinábrio, sulfur spike, potent sulfur, água |
| Cavernas de gelo (26.x)¹ | `ice_caves`: faixas de superfície, `large_icicle`, `icicle_cluster`, fendas, `ice_cave_ore_*` | gelo compactado, calcita, icicle, brittle ice, ice crystal, neve |
| Líquen brilhante, magma submerso | `MultifaceGrowth`, `UnderwaterMagma` | glow lichen, magma (EFR) |
| Deep Dark (1.19)¹ | `deep_dark`: `sculk_patch_deep_dark`, `sculk_vein`, sem aquíferos | sculk, veia, catalisador, sensor, shrieker |
| Masmorras profundas | `monster_room_deep` | spawner e baú com os mobs e o loot de masmorra do pack (Forge `DungeonHooks`/`ChestGenHooks`) |
| Nascentes de água e lava | `SpringFeature` | água, lava |

¹ Blocos do [Et Futurum Chrono](https://github.com/Akashiic/Et-Futurum-Chrono). Com o Et Futurum Requiem comum essas
partes ficam desligadas e o resto é gerado igual.

Os blocos que emitem luz (lava, líquen, glow berries, ametista, magma) saem iluminados, e os fluidos com lado aberto
começam a escorrer, como na 1.18.

**Fora:** axolotl e glow squid. Raízes pendentes, terra enraizada e a azaleia que cresce acima da caverna só nascem com o
relevo novo (`overworld.enabled`). Os demais recursos dessas
cavernas são gerados.

## O que gera na superfície (só em chunks novos)

Com o Et Futurum Chrono, por bioma 1.7.10:

| onde | plantas |
|---|---|
| planície, floresta, rio | bush |
| ao lado da água, fora de biomas frios | firefly bush |
| deserto, mesa e outros biomas de areia | capim seco baixo e alto, flor de cacto sobre os cactos |
| florestas de folha larga | folhas caídas (muitas na floresta escura), red shrub |
| floresta de bétulas | wildflowers |
| em volta de cada pale oak | musgo pálido, tapete, musgo pendente, eyeblossom, resina no tronco |
| em volta de cada poplar | folhas caídas, shelf mushroom no tronco |

As árvores pale oak e poplar são geradas pelo próprio Et Futurum Chrono; o VitaGenesis só enfeita as que encontra.
Um chunk que já existia (pré-gerado ou explorado) nunca recebe plantas, nem na borda com chunks novos.

Com o relevo novo ligado (`overworld.enabled`), as árvores, plantas, corais, neve e gelo de cada bioma são os da 26.4, um por um
(`docs/DESIGN.md` §8.9), no lugar dos desta tabela e dos da próxima.

### Oceanos

O bioma continua sendo o oceano da 1.7.10; o ruído de temperatura da 1.18 decide que oceano novo fica em cada lugar, e
as quantidades são as da 26.4:

| oceano | fundo | o que nasce |
|---|---|---|
| quente | areia | recifes de coral (árvore, garra e cogumelo, 5 cores), pepino-do-mar, erva-marinha |
| morno e morno profundo | areia | alga, muita erva-marinha |
| comum, frio e as versões profundas | cascalho | alga, erva-marinha (alta nos profundos) |
| rio e pântano | sem mudança | erva-marinha |

Biomas com neve ficam como estão. O oceano quente é o mais raro, como na 1.18. Com o Neo States ou o LiquidLogged,
corais e pepinos-do-mar já nascem com água dentro; sem eles, funcionam com um vão de ar em volta.

## Estruturas

Com o Et Futurum Chrono, as estruturas da 26.4 montadas com os arquivos do próprio jogo (peças, baús, spawners e
quantidades são os de lá):

| estrutura | onde | o que traz |
|---|---|---|
| Cidade antiga | Deep Dark, piso ≤ −64 | shriekers que chamam o warden, baús com fragmento de eco |
| Câmaras de desafio | camada profunda, piso ≤ −64 | spawners de desafio (breeze, bogged, husk e outros), cofres |
| Mansão da floresta | Roofed Forest e Pale Garden | vindicator, evoker (e os vex dele), allay preso |
| Posto de saqueadores | planície, deserto, savana, taiga, neve, montanha | pillagers em volta, allay ou golem preso |
| Fortaleza do Nether | nos lugares da 26.4, sorteados com os bastiões | blaze, esqueleto wither, baús da 26.4 |
| Portal em ruínas do Nether | todo o Nether | obsidiana, baú, magma |
| Bastião em ruínas | Nether, menos Basalt Deltas | piglin, piglin bruto, hoglin |
| Vilas | planície, deserto, savana, neve e taiga, cada um com o seu estilo | aldeões sem emprego, blocos de trabalho, sino, golem, gatos |
| Ruínas de trilha | enterradas em taigas, selvas e bétulas altas | cascalho suspeito com cacos e moldes |
| Acampamento abandonado | florestas, taigas, savana, pântano, um modelo por bioma | baú e barris |
| Ruínas oceânicas | fundo dos oceanos, de pedra ou de arenito | drowned, baú, areia ou cascalho suspeito |
| Iglu | Ice Plains e Cold Taiga | metade tem laboratório com aldeão e aldeão zumbi |
| Tesouro enterrado | praias | baú com coração do mar |
| Fóssil do Nether | Soul Sand Valley; no terreno da 1.7.10, também sobre areia das almas | ossos, às vezes um dried ghast |
| Cidade do End | ilhas externas do End, nos lugares da 26.4 | shulkers, baús, e o navio com a elytra na moldura e a cabeça de dragão |

- **As do fundo** nascem junto com a camada, também embaixo de chunks antigos. **Todas as outras** só nascem
  onde nenhum chunk do lugar delas existia: num mundo pré-gerado, só fora da área pré-gerada.
- `/vitagenesis locate <estrutura>` (operador) mostra a mais próxima. O `/locate` do Et Futurum Chrono também acha
  todas elas, com os nomes da 26.4 (`fortress`, `bastion_remnant`, `ruined_portal_nether`, `nether_fossil`, `end_city`).
- **No relevo novo** (`overworld.enabled`), todas ficam nos lugares da 26.4 para a mesma semente, e o chão se molda a
  elas em vez de elas procurarem terreno plano. As fortalezas (128, em anéis), minas (também abaixo de 0 e nas
  badlands), pirâmides, templos da selva e cabanas da 1.7.10 vão para os lugares e alturas da 26.4
  (`structures.newPlaces`), e o `/locate` as acha: `stronghold`, `mineshaft`, `mineshaft_mesa`, `desert_pyramid`,
  `jungle_pyramid`, `swamp_hut`. Nenhuma nasce cortada na divisa com chunks antigos.
- **Vilas**: nos lugares das vilas da 1.7.10, metade é da 26.4 e metade continua antiga, com as casas que outros mods
  põem nelas (`villageShare`: 0 só antigas, 1 só novas). Na neve e na taiga, onde a 1.7.10 não tem vilas, são todas da
  26.4. Se outro mod trocar o gerador de vilas do terreno, só ele faz vilas. Vila que já existe não muda.
- Cada uma tem a sua chave em `structures`, e as listas de biomas também ficam ali.
- **Mapas de estrutura**: os baús trazem os mapas de exploração da 26.4, e o cartógrafo os vende. O item é do Et Futurum
  Chrono; o VitaGenesis acha a estrutura, sem gerar chunk, e cada mapa leva a uma que nenhum outro mapa mostrou. Precisa das
  duas versões novas juntas; com um Chrono mais velho, os baús só ficam sem os mapas.
- **Pirâmide do deserto** do relevo novo: terracota no lugar da lã e a sala enterrada com areia suspeita da 26.4. Os baús são
  os da 1.7.10, com o loot que outros mods põem neles. Pirâmide que já existe não muda.
- Naufrágio e portal em ruínas da superfície já são gerados pelo Chrono.
- Nas cavernas de enxofre nascem cubos de enxofre; no Deep Dark, na cidade e nas câmaras não nasce mob comum.
- **Arquivos do jogo**: são da Mojang e não vêm no mod. No primeiro início o servidor baixa o jogo 26.4.1 da Mojang
  (43 MB) e guarda os ~4 MB de que precisa na pasta `vitagenesis/`, ao lado de `config/`. Sem internet, ponha ali o
  `minecraft-26.4.1.jar` (o do cliente) ou o `minecraft-26.4.1.zip` que outro servidor guardou. Sem os arquivos e com
  as estruturas ligadas o servidor **não abre**, porque os chunks ficariam sem elas para sempre;
  `structures.enabled=false` desliga tudo.

## Requisitos

| | versão |
|---|---|
| Below Core | API ≥ 4 (`0.1.0-beta.4` ou mais novo: só o core, sem conteúdo próprio) — obrigatório |
| Et Futurum Requiem | 2.6.59-GTNH testado — recomendado (sem ele: só cavernas, aquíferos, túneis e masmorras) |
| ou Et Futurum Chrono | `master` de 2026-12-23 (PR 10) ou mais nova — para as cavernas de enxofre e gelo, dripleaf, spore blossom, as plantas de superfície e os oceanos |
| GTNHLib | 0.11.40+ |

**Só no servidor.** O VitaGenesis não adiciona blocos, itens nem pacotes; os clientes precisam apenas do que o pack já
tem (Below Core e Et Futurum).

## Instalação no servidor existente (mundo pré-gerado de 0 a 256)

1. **Backup do mundo.**
2. **Piso do Below Core**: o `general.minY` de `config/akashicbellow.cfg` é travado no primeiro boot com o Below Core
   (`<mundo>/akashicbellow.dat`). Para −128, ajuste **antes** desse boot; depois não dá para mudar. O VitaGenesis
   funciona com qualquer piso (testado em −64 e −128).
3. **Et Futurum**: musgo/azaleia e dripstone são "experimentos" do EFR, desligados por padrão. Para as cavernas
   verdejantes e de gotejamento, em `config/etfuturum/experiments.cfg`:
   `B:enableMossAzalea=true` e `B:enableDripstone=true`. Esses blocos passam a ser registrados, então a mesma
   configuração tem de ir **para os clientes também** (servidor e cliente precisam do mesmo conjunto de blocos).
4. Instale o Below Core (servidor e clientes) e o VitaGenesis (servidor) juntos. Os chunks recebem o subsolo e as
   cavernas à medida que são carregados; um pré-gerador que carregue os chunks também dispara a geração.

Chunks cujo subsolo foi gerado **sem** o VitaGenesis (por exemplo, se o Below Core rodar antes sozinho) nunca são
escavados depois: podem ter construções de jogadores. Por isso os dois entram juntos.

## Configuração (`config/vitagenesis.cfg`)

| opção | padrão | |
|---|---|---|
| `caves.enabled` | true | interruptor geral |
| `caves.retrogen` | true | escavar também o subsolo de chunks salvos antes do Below Core (só Y < 0) |
| `caves.noiseCaves` / `aquifers` / `carvers` / `oreVeins` | true | partes do estágio de terreno |
| `caves.seal` | 4 | camadas sólidas sempre mantidas logo abaixo de Y 0 (mínimo 3; com 4 o fogo nas cavernas chega no máximo a Y −2) |
| `caves.fade` | 8 | blocos abaixo do selo em que as cavernas se fecham suavemente (sem teto plano) |
| `features.geodes` / `dripstoneCaves` / `lushCaves` / `glowLichen` / `underwaterMagma` / `monsterRooms` / `springs` | true | recursos de caverna |
| `features.fossils` / `caveMarkers` | true | no relevo novo: fósseis; azaleias e nascentes de enxofre na superfície, acima das cavernas |
| `features.lushPlants` | true | dripleaf e spore blossom nas cavernas verdejantes (Et Futurum Chrono) |
| `features.sulfurCaves` / `iceCaves` | true | cavernas de enxofre e de gelo (Et Futurum Chrono) |
| `features.sulfurCaveReach` / `iceCaveReach` | 0.25 | quanto o clima pode se afastar do ideal de cada uma; maior = mais comum |
| `features.iceCaveTemperatureWeight` | 1.0 | peso da temperatura do bioma 1.7.10 de cima nas cavernas de gelo (0 = só o ruído) |
| `surface.plants` | true | plantas das versões recentes na superfície de chunks novos (Et Futurum Chrono) |
| `surface.oceans` | true | recifes, alga, erva-marinha e pepino-do-mar em chunks novos (Et Futurum Chrono) |
| `surface.oceanSand` | true | fundo de areia nos oceanos quentes e mornos, em vez de cascalho |
| `features.flowingFluids` | true | fluidos com lado aberto começam a escorrer |
| `features.deepDark` | true | Deep Dark (Et Futurum Chrono) |
| `features.deepDarkErosion` | −0.225 | erosão abaixo da qual há Deep Dark; maior = mais comum |
| `nether.enabled` | true | terreno, biomas, plantas, minérios e tudo o mais que a 26.4 gera no Nether, em chunks novos (Et Futurum Chrono com os blocos carmesim e distorcidos ligados; sem isso o Nether fica como era) |
| `end.enabled` | false | terreno, biomas e decoração da 26.4 no End, em chunks novos: os dez pilares, as plantas do coro, as ilhas pequenas e os portais de volta (Et Futurum Chrono com `endDimensionProvider` ligado; sem isso o End fica como era). Desligado até o teste final com o modpack inteiro. Use com um End vazio (sem a pasta `DIM1`), porque os chunks antigos não se emendam nos novos |
| `structures.enabled` / `download` | true | estruturas; baixar os arquivos do jogo da Mojang se faltarem |
| `overworld.enabled` | true | relevo, biomas, água, cavernas, veios, árvores e plantas da 26.4 na superfície, em chunks novos da dimensão 0 (mundo do tipo padrão); o subterrâneo também é o da 26.4 (minérios, geodos, masmorras, lagos de lava, cavernas de cada bioma). Os chunks que já existem não mudam, e o relevo novo se emenda neles |
| `overworld.oldOres` | false | no relevo novo, manter os minérios da 1.7.10 de Y 0 para cima (com terra, cascalho e as pedras do Et Futurum) e os da camada profunda abaixo; os minérios de outros mods são os mesmos nos dois casos |
| `overworld.modBiomes` / `modBiomeShare` | true / 1,25 | biomas de outros mods no relevo novo, e quanto do terreno do clima deles ocupam (1,25 dá mais ou menos a área que tinham) |
| `structures.ancientCities` / `trialChambers` / `mansions` / `pillagerOutposts` / `bastions` / `fortresses` / `netherRuinedPortals` / `netherFossils` | true | cada estrutura; sem `fortresses`, as fortalezas ficam nos lugares da 1.7.10 |
| `structures.newPlaces` | true | no relevo novo, fortalezas, minas, pirâmides, templos e cabanas nos lugares da 26.4; `false` = nos da 1.7.10 |
| `structures.endCities` | true | cidades do End; precisam das ilhas externas (as de `end.enabled`, as do Et Futurum Chrono, `endDimensionProvider`, ou de outro mod) e dos blocos de purpur |
| `structures.surfaceDimensions` / `netherDimensions` / `endDimensions` | 0 / −1 / 1 | dimensões das estruturas da superfície, das do Nether e das do End |
| `structures.mansionBiomes` / `outpostBiomes` / `noBastionBiomes` | listas | biomas, pelo nome |
| `structures.spawns` | true | mobs da 26.4 no lugar certo (Deep Dark, estruturas, cavernas de enxofre) |
| `layer.dimensions` | 0 | dimensões em que o VitaGenesis gera a camada; as outras com camada do Below Core (habilitadas à mão ou reclamadas por outro mod, como a Mining e a The Other do Akashic ATM Family) ficam com o subsolo delas |
| `layer.fillBlock` | auto | bloco da camada (`auto`: deepslate do EFR, ou pedra) |
| `layer.ores` | true | minérios, tufo e cascalho da 1.18 |
| `layer.oreCountMultiplier` / `scaleBottomAnchoredCounts` | 1.0 / true | multiplicador de todos os minérios; densidade da 1.18 com pisos diferentes de −64 |
| `layer.packOres` | true | lista embutida: todos os minérios do pack com variante de deepslate no EFR (Ars Magica 2, Thaumcraft, AE2, Draconic Evolution, metais, ósmio), densidade medida no pack (docs/DESIGN.md §2.1); atualizações do VitaGenesis trazem os valores novos |
| `layer.extraOres` | vazio | acrescenta ou substitui minérios: `minério;tamanho;veios por chunk;minY;maxY[;descarte no ar]`, alturas absolutas ou `bottom+N`; mesmo nome de minério substitui o da lista embutida, contagem 0 remove |
| `features.lushHumidity` | 0.7 | umidade mínima das cavernas verdejantes (1.18: 0.7) |
| `features.lushRainfallWeight` | 1.0 | peso da chuva do bioma 1.7.10 de cima na umidade (0 = só o ruído da 1.18) |
| `features.dripstoneContinentalness` | 0.8 | continentalidade mínima das cavernas de gotejamento (1.18: 0.8) |

Mudanças valem para chunks gerados depois; chunks já gerados nunca são regerados. Mudar as opções de `caves` num
mundo já explorado cria bordas que não casam (uma caverna cheia d'água ao lado de uma vazia pode inundá-la): o
Below Core grava a versão do gerador (com essas opções) por dimensão e avisa no log quando ela muda.

Com piso −16, a lava global da 1.18 (piso + 10) ocupa quase toda a camada; o comportamento pensado é para −64 ou mais
fundo. Auditoria, testes no pack real e a checklist de limitações do Below Core: [docs/AUDIT.md](docs/AUDIT.md).

## API para outros mods

Outros mods podem pôr features na decoração da camada profunda, no passo certo da 1.18, compilando contra o
`VitaGenesis-<versão>-api.jar` (pacote `com.akashiic.vitagenesis.api`, versão lida por `VitaGenesisAPI.apiVersion()`):

```java
// até o postInit; o VitaGenesis precisa estar presente (dependência "after:vitagenesis")
VitaGenesisAPI.registerFeature("meumod:meu_minerio", "1", Step.UNDERGROUND_ORES, (region, random, context) -> {
    // origens no chunk central; escrita só pelo IDeepRegion do Below Core (minY..-1, região 3x3)
});
```

- As features de um passo rodam depois das do próprio VitaGenesis nesse passo, entre si pela ordem do id.
- Cada uma tem o seu `Random`, derivado da seed, do chunk e de um hash do id: incluir ou tirar uma feature não muda as
  outras.
- `IDeepContext` dá o teto da camada (o selo abaixo de Y 0) e o bioma de caverna da coluna
  (`caveBiome(x, z)`) ou do bloco (`caveBiome(x, y, z)`, API 4: no relevo novo ele muda com a altura).
- Só rodam nas dimensões de `layer.dimensions` (e o `appliesTo` da feature filtra mais). Uma exceção numa feature é
  registrada no log e não interrompe a decoração.
- Os ids e versões entram na versão do gerador: o Below Core avisa quando o conjunto muda num mundo. O relatório do
  self-test lista cada feature com tempo e blocos colocados.

## Compilar e testar

```bash
(cd ../BelowCore && VERSION=0.1.0-beta.4 ./gradlew build)   # o build usa os jars do Below Core ao lado
VERSION=0.1.0-beta.9 ./gradlew build                        # jar em build/libs (com testes unitários)
tools/selftest.sh -64                                       # servidor dedicado, 3 fases, piso -64
tools/selftest.sh -128                                      # idem, piso -128
tools/selftest.sh -64 -Petfuturum.jar=<etfuturum-...-dev.jar>  # idem, com o Et Futurum Chrono
tools/clienttest.sh                                         # cliente headless (xvfb-run; EGL/Mesa: libegl1 libegl-mesa0 libgles2)
tools/crucibletest.sh <cópia do servidor>                   # self-test no servidor real (Crucible + pack), linha de comando de produção
tools/clienttest.sh overworld               # imagens do relevo novo no cliente
tools/netherbench.sh <servidor> <cenários> <saída> <cenário>...  # tempo do Nether: 1.7.10, Netherlicious, novo, pack inteiro
```

CI: cada push (em qualquer branch) e cada pull request compila contra a `main` do Below Core, roda os testes
unitários e publica, sem zip, o jar do mod e o `VitaGenesis-<versão>-api.jar` como artefatos da execução, em Actions
(`.github/workflows/build.yml`; versão `0.1.0-beta.9-<commit>`).

O self-test cria um mundo "pré-gerado" sem subsolo, liga a geração e verifica a retrogen dele e uma área nova,
procura uma área verdejante e uma de gotejamento (com o Et Futurum Chrono, também uma de enxofre e uma de gelo, e
as plantas de superfície em oito biomas), confere piso, selo, luz e recursos, e relê tudo numa JVM nova.
Relatórios em `run/server/vitagenesis-selftest-*.txt`. O teste de cliente põe a câmera dentro de uma caverna
verdejante e de uma de gotejamento, confere que o cliente recebeu os mesmos blocos, luz e faces de líquen que o
servidor e tira screenshots (`run/client/screenshots/`); rode-o depois do `selftest.sh`, de quem ele copia a
configuração de experimentos do EFR.

O `netherbench` mede a geração, as cascatas e o tick do Nether com os jars reofuscados, em Java 21; como montar o
servidor e o que cada número quer dizer está em `tools/netherbench/README.md`, e a linha de base no §10 do
`docs/DESIGN.md`.

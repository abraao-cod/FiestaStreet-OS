# Testes no carro — FiestaStreet-OS (ajustes pequenos sobre o LiteDash original)

Regra de ouro: **nunca mexer na tela dirigindo**. Faça os testes com ajuda
de outra pessoa ou com o carro parado. Os testes andando são só para
observar, não para configurar nada.

## Antes de sair

- [ ] APK instalado na multimídia e definido como tela inicial.
- [ ] ELM327 Mini plugado na porta OBD (embaixo do painel, lado do motorista).
- [ ] ELM327 pareado por Bluetooth (PIN `1234` ou `0000`).
- [ ] Mapa offline de Goiás baixado (minimapa sem internet).
- [ ] Troca de óleo cadastrada (km do hodômetro + data) como ponto de partida.
- [ ] Rota de Casa salva no mapa.

## Teste 1 — carro parado, motor desligado

1. Abrir o FiestaStreet-OS: a tela inicial é a home original do LiteDash
   (widgets, barra de apps) com a pastilha "Motor — °C" no canto superior
   direito. Conferir os favoritos da barra: Android Auto/Zlink, Maps,
   Waze e Spotify (se instalados).
2. Abrir o OBD e conectar no ELM327 pareado.
3. Esperado: a pastilha passa a mostrar a temperatura real do motor.
   Tocar na pastilha abre a Oficina/OBD original do LiteDash.
4. Abrir Diagnóstico: anotar quais PIDs respondem (0x05, 0x2F, 0x0C, 0x0D…).
   PIDs sem resposta aparecem como "sem resposta" — isso é normal em clones
   de ELM327 e define o que entra no fallback manual.

## Teste 2 — carro parado, motor ligado

1. Deixar o motor esquentar e observar a temperatura subindo na
   pastilha do canto (âmbar a partir de 105 °C).
2. Confirmar: RPM e velocidade (0 km/h) ao vivo.
3. Testar o player de música (Spotify e música baixada) e a capa do álbum.
4. Testar a câmera de ré: engatar a ré e ver se a imagem abre em tela cheia.
   Se não abrir sozinha, usar o botão manual e anotar — o gatilho precisa
   ser ajustado.
5. Testar o mapa original do LiteDash e os atalhos Maps/Waze da barra.
6. Testar o rádio FM pelo painel de mídia original e o Spotify.

## Teste 3 — andando (só observar)

1. Rodar um trajeto conhecido e observar: temperatura estabilizada, consumo
   médio, nível de combustível e autonomia estimada.
2. Anotar a temperatura normal de cruzeiro do Fiesta — é ela que calibra os
   limites de 105/110/112 °C.
3. Confirmar que o histórico da viagem foi salvo (temp. máxima, consumo
   médio, km).
4. Testar o Zlink/Android Auto via Bluetooth durante o trajeto.

## Teste 4 — alerta (só se acontecer de verdade)

Se a temperatura passar de 110 °C, o esperado é: pastilha vermelha +
faixa vermelha no topo + som + voz do Jarvis, tudo junto. O botão
"Entendido" silencia a voz, mas a faixa continua enquanto estiver quente. **Não force superaquecimento.** Se o alerta disparar
sem motivo, anote a temperatura real e o PID lido — pode ser leitura errada
do clone do ELM327.

## O que anotar e me mandar depois

- Quais PIDs responderam e quais não responderam.
- Temperatura normal andando e temperatura máxima registrada.
- Se a câmera de ré abriu sozinha ou só pelo botão.
- Se o Zlink conectou normalmente com o FiestaStreet-OS como launcher.
- Qualquer travamento ou lentidão (a multimídia tem 4 GB de RAM e CPU A53).

## Teste 5 — Rocam no modelo nativo: selecionar, via, farol e freio (19/12/2026)

Mudança pedida no vídeo narrado: nada de bloco estático do carro na home
("não é um papel de parede"). O Rocam agora vive no modelo nativo do
LiteDash, igual aos outros carros, e a pastilha de arrefecimento continua
no canto superior direito da home.

Selecionar o carro:
1. Abrir Ajustes → Seu carro → Modelos. Em "Modelos baixados" tem que
   aparecer **Ford Fiesta Rocam Sedan** junto dos outros (se nenhum modelo
   estava escolhido, ele já vem pré-selecionado).
2. Tocar nele pra selecionar. Na aba do carro, o giro 360° mostra o Rocam
   prata; a cor pode ser trocada no seletor como nos outros modelos.
3. Se NÃO aparecer: fechar e reabrir o app uma vez (o pacote é instalado
   antes do escaneamento na abertura) e conferir de novo. Anotar o que
   aparece na lista.

Vista da via (traseira + estrada se movimentando):
1. Na home, abrir a peça/tela da via (carro de costas na estrada). Tem que
   ser a TRASEIRA do Rocam, no sentido da via, com as faixas se
   movimentando conforme a velocidade (OBD ou GPS), fluido igual aos
   carros do sistema.
2. Trocar o tema (claro/escuro, designs): o carro acompanha o tema, sem
   bloco destoando.

Farol pelo ILL (parado, pode ser na garagem):
1. Se o LiteDash ainda não aprendeu o sinal do farol: Ajustes → Aparência
   → "Quando é noite?" → Luces del auto → Aprender, seguindo os passos
   (foto com farol desligado, foto com farol ligado). É o mesmo sinal ILL
   que acende os LEDs dos botões da central.
2. Com a vista da via aberta, ligar o farol do carro: o feixe amarelo
   clareia a estrada à frente do modelo. Desligar o farol real: o feixe
   apaga junto.
3. Anotar: aprendeu de primeira? Atraso entre farol real e feixe?

Luz de freio (andando, passageiro observando):
1. Acelerar até uns 40 km/h e frear normal até ~25: as lanternas
   traseiras do modelo acendem forte (vermelho vivo + brilho) durante a
   redução.
2. Soltar o freio e manter velocidade: apaga em ~1 s, sem piscar.
3. Reduzir só tirando o pé (sem freio): idealmente NÃO acende, ou acende
   só em redução forte. Anotar se acendeu.
4. Limiares atuais (fiesta/FiestaCarModel.kt, objeto BrakeLight): queda de
   3 km/h em até 1,5 s, velocidade acima de 8 km/h, mínimo 0,9 s aceso.
   Se piscar à toa, subir DROP_KMH pra 4–5; se demorar a acender, baixar
   pra 2. Anotar o comportamento pra calibrar.

## Teste 6 — HUD da vista do carro em movimento (v1.11.7, 19/12/2026)

Aprovado pelo Abraão ("Perfeito bora fazer"): minimapa neon circular,
indicadores, velocímetro de animais, bomba rotativa e widget de música
**só na vista do carro em movimento em tela grande** (tocar na peça Estrada
pra abrir em grande). A home não muda além da pastilha da 1.11.6.

1. Abrir a vista da via em grande: Rocam de costas, estrada se movendo
   proporcional à velocidade (parado = parada), minimapa circular no topo
   central com o mapa vivo real, indicadores no topo direito, animais no
   canto inferior esquerdo com digital no centro, bomba no centro inferior
   alternando Autonomia → Consumo médio → Instantâneo a cada 3 s com
   pontinhos, música no canto inferior direito com anterior/pausar/próxima.
2. Sem ELM327/GPS: bomba mostra "sem leitura", digital "—", minimapa em
   modo Livre (sem rota fingida). Com navegação ativa (Maps/Waze/guia), a
   próxima curva aparece na pílula do minimapa.
3. Personalizar: segurar a peça Estrada → personalizar → "Elementos do
   Fiesta": cada elemento tem mostrar/ocultar, tamanho P/M/G e posição
   (6 âncoras), salvo na hora no dado da peça, como os outros widgets.
   Conferir que ocultar/mover reflete na vista em grande e persiste ao
   reabrir o app. Limite: os elementos não são peças soltas da grade da
   home (não dá pra arrastar célula a célula como um widget); posição é
   por âncora e tamanho é P/M/G.
4. Temas: trocar Design claro ↔ escuro e conferir que painéis/textos
   acompanham o tema (superfície/borda/texto do tema). O minimapa é neon
   escuro nos dois, de propósito (estilo PopkaMaps aprovado).
5. Ângulos: girar o Rocam com o dedo na home e em Ajustes → Seu carro,
   com farol ligado e freando: brilho de farol/lanterna em cada quadro
   conforme luzes.json. Quadro 02 (frente) não tem lanterna e 06 (trás)
   não tem farol — sem brilho inventado nesses. Posições são estimativas
   visuais: anotar onde o brilho não bate no farol/lanterna de verdade.
6. Indicadores: arrefecimento azul normal, âmbar ≥105 °C, vermelho
   piscando >110 °C; farol azul ligado; acima de 5 km/h com farol
   desligado (ILL aprendido) aparece "Ligue o farol" com som/voz a cada
   30 s, some ao ligar ou baixar a velocidade. Check engine só com código
   de falha lido. Sem ABS, sem Jarvis.

## Teste 7 — Horizontal em todos os temas (1.11.8)

1. Em 1024×600 deitado, trocar um a um os Designs (Grafito, Nube,
   Pista, Ruta, Neón, Esmeralda, Bosque/Natal): pastilha
   "Arrefecimento" sempre visível abaixo da barra superior, sem
   corte, inclusive com a barra de apps à direita.
2. Com a peça Estrada no tamanho padrão de cada tema (sem tocar pra
   ampliar): indicadores (temperatura/check/farol) e bomba visíveis
   sobre a via; minimapa/animais/música só na vista grande.
3. Tocar no carro (vista grande) e na tela dividida: HUD completo,
   nada cortado nas bordas, em tema claro e escuro.
4. Alertas: "Ligue o farol" acima de 5 km/h e faixa de
   arrefecimento >110 °C aparecem dentro da tela em qualquer
   tamanho de peça.

## Teste 8 — Peças nativas (1.11.8, sem HUD)

1. Adicionar widget → grupo Seu carro: Minimapa circular, Bomba de
   gasolina, Velocímetro de animais e Indicadores aparecem na lista.
2. Adicionar cada uma: mesmo cartão/cantos das peças nativas,
   proporcionais, arrastar e redimensionar em Personalizar igual aos
   widgets do sistema; nada gigante nem cortado em 1024×600.
3. Minimapa se move com posição/direção (GPS); sem GPS mostra o
   estado de espera do mapa nativo, sem fingir posição.
4. Vista do carro (tocar na Estrada): sem HUD sobreposto; estrada,
   farol e freio como antes. Pastilha e "Ligue o farol" na home.
5. Trocar temas claro/escuro: peças acompanham o tema.
6. Persistência (bug da 1.11.7: fechar configurações não salvava):
   adicionar as 4 peças, mover/redimensionar, fechar Personalizar,
   fechar e reabrir o app: peças no mesmo lugar e tamanho. A
   persistência é a do sistema (DashboardStore grava o acomodo a cada
   mudança, sem depender de botão salvar/fechar).
7. Lanterna parado: com velocidade ~0, lanternas de freio acesas de
   forma contínua e suave (mostra que está parado), sem piscar;
   andando apaga; desacelerando acende forte. Vale na vista da via e
   em todos os ângulos do giro. Sem leitura de velocidade, apagada.

## Teste 9 — Luzes no lugar e minimapa neon (1.11.9)

1. Vista da via parado: brilho vermelho fraco SOBRE as lanternas
   traseiras (não no para-choque/rodas); freando, forte no mesmo lugar.
2. Girar o Rocam na home e em Ajustes → Seu carro: farol/lanterna
   acesos sobre as peças nos 8 ângulos, nada flutuando fora do carro.
   Conferir com docs/preview-popkamaps/folha-luzes-marcadores-8-quadros.png.
3. Minimapa circular: fundo bem escuro, ruas finas azuis, seta branca
   grande apontando pra cima (heading-up), sem visual claro de mapa comum.
4. Com guia interna ativa (rota no LiteDash): rota verde brilhante no
   minimapa e próxima curva no topo da peça; sem guia, sem rota fingida.
5. Peças continuam arrastáveis/redimensionáveis e salvando ao fechar.

## Teste 10 — Biblioteca, primeira leva (1.11.10)

1. Adicionar widget → Seu carro: aparecem Cluster, Medidores do motor
   e Brilho de movimento, além das peças anteriores.
2. Adicionar as 3, mover/redimensionar, fechar e reabrir: salvou.
3. Sem OBD: Cluster e Medidores mostram "—"/sem leitura, nada inventado.
4. Com ELM327: arco de RPM acompanha o giro (vermelho perto de
   5.500 rpm), combustível segmentado bate com o nível, medidores
   acompanham arrefecimento/voltagem/acelerador/carga.
5. Brilho de movimento: parado sem brilho; acelerando borda verde;
   freando borda vermelha; constante azul discreto.
6. Trocar temas claro/escuro: peças acompanham, sem bloco destoante.

## Teste 11 — Pacote do Rocam refeito (1.11.11)

1. Girar o carro em Ajustes → Seu carro pelos 8 ângulos: nenhuma peça
   faltando (traseira do perfil inteira, lanternas, faróis, espelhos,
   maçanetas, rodas com pneu).
2. Sem barras cinzas nas laterais e sem roda solta sob o para-choque.
3. Sombra e reflexo encostados nos pneus, carro sem flutuar, em tema
   claro e escuro.
4. Farol (ILL) e luz de freio acendem sobre as peças nos 8 ângulos.

## Teste 12 — Identidade (1.11.12)

1. Instalar por cima: configurações e layout continuam como estavam.
2. Ícone novo (mapa escuro, rota verde, seta branca) na gaveta de
   apps e como tela inicial; nome FiestaStreet-OS embaixo do ícone.
3. Ajustes → Sistema → Sobre: "FiestaStreet-OS 1.11.12" e crédito
   "Base LiteDash (GPL-3.0)".
4. Se a central mascarar o ícone (redondo/squircle), a seta não pode
   estar cortada.

## Teste 13 — Tela pronta Fiesta + biblioteca P1 (1.11.13)

1. Instalar por cima: seu layout atual continua (nada é apagado).
2. Ajustes → Designs: aplicar **Fiesta** (primeiro da galeria). A
   tela nasce montada: minimapa neon, bomba, indicadores e alertas
   à esquerda; Rocam na estrada no centro, brilho embaixo; cluster,
   animais e medidores à direita. Conferir com a prévia
   docs/preview-popkamaps/previa-design-fiesta-1024x600.png.
3. Arrastar/redimensionar uma peça, fechar e reabrir: salvou.
   Deshacer volta ao layout anterior.
4. Adicionar widget → Seu carro: Gráfico ao vivo, Medidor
   configurável e Alertas aparecem. Tocar no medidor troca o sinal
   e a escolha fica salva ao reabrir.
5. Dirigindo: gráfico desenha RPM/arrefecimento/velocidade reais;
   brilho acende a borda lateral do lado da curva; alertas mostram
   "tudo normal" ou o limiar estourado. Sem OBD, "—"/sem leitura.

## Teste 14 — Velocímetro da biblioteca (1.11.14)

1. Instalar por cima: seu layout atual continua (nada é apagado,
   nem se tiver o velocímetro de animais nele).
2. Ajustes → Designs → aplicar **Fiesta**: à direita, cluster,
   **Velocímetro** novo (arco 0–200) e medidores. Conferir com a
   prévia docs/preview-popkamaps/previa-design-fiesta-1024x600.png.
3. Adicionar widget → Seu carro: **Velocímetro** aparece; o de
   animais continua lá pra adicionar se quiser.
4. Dirigindo: agulha e digital acompanham a velocidade real; acima
   de 100 âmbar, acima de 140 vermelho. Parado/sem OBD: "—".
5. Arrastar/redimensionar, fechar e reabrir: salvou.

## Teste 15 — Widget do farol (1.11.15)

1. Instalar por cima: seu layout atual continua (nada é apagado).
2. Se o sinal ainda não foi aprendido: Ajustes → Aparência → Quando
   é noite? → Luces del auto → Aprender, seguindo os passos com o
   farol apagado e depois aceso.
3. Ajustes → Designs → aplicar **Fiesta**: embaixo do carro, no
   centro, a peça **Farol** grande. Ligar e desligar o farol do carro:
   a peça acende azul ("Farol aceso") e apaga cinza ("Farol apagado").
   Sem sinal aprendido, mostra "Farol: sem leitura" e o toque abre
   Ajustes → Aparência.
4. Andar acima de 5 km/h com o farol apagado: a peça mostra
   "Ligue o farol" com borda âmbar (além do alerta sonoro que já
   existia). Acender o farol limpa o alerta.
5. Adicionar widget → Seu carro: **Farol** também aparece pra pôr em
   qualquer layout. Arrastar/redimensionar, fechar e reabrir: salvou.

## Teste 16 — Chip fixo de arrefecimento removido (1.11.16)

1. Rodar no emulador Essgoo 1024×600 (ou instalar por cima): a tela
   inicial não tem mais o chip fixo "Arrefecimento — °C" no canto,
   em nenhum tema e com a barra em qualquer posição.
2. A temperatura continua nas peças: Indicadores, Medidores do motor
   e Alertas mostram o valor (ou "—" sem OBD).
3. Alerta acima de 110 °C continua: banner vermelho no topo + som/voz,
   com "Entendido (silenciar voz)". Sem OBD, nenhum alerta dispara.
4. Layout, Design Fiesta e demais peças iguais aos de antes.

## Teste 17 — Alertas, simulação e consumo (1.11.22)

1. Parado, ligar a **Simulação**: no pico (2 °C acima do alarme) aparece o
   cartão vermelho, com bipe e voz. Abrir Ajustes durante o pico: ele continua por cima.
2. Repetir com o Waze na frente: bipe e voz tocam, sem cartão.
3. "Entendido" cala o som; o cartão fica até esfriar.
4. Passageiro observando: andar com a simulação ligada. Acima de 5 km/h ela
   para sozinha e o botão some.
5. Ajustes → **Fiesta**: desligar a voz (fica só o bipe) e trocar o aviso do
   farol entre Dia e noite, Só à noite e desligado.
6. À noite, andando com o farol apagado: até 3 avisos; "Entendido" cala até
   o farol acender.
7. Anotar no Diagnóstico se o carro responde **MAF** e **5E**: sem os dois,
   consumo médio e autonomia ficam em "—".
8. Peça Medidores do motor baixa (tela Fiesta): um desenho só.

## Teste 18 — Rocam 3D, câmeras e placa (1.11.24)

1. Com o Rocam escolhido, a peça Estrada mostra o carro visto de cima, a
   pista e o mato. Abrir em grande e em peça pequena: nada cortado no carro.
2. Farol real ligado e desligado: o feixe e as lanternas acompanham.
3. Frear: lanternas e chão vermelho mais fortes.
4. Andando: faixas correm com a velocidade, sem engasgar. Anotar travadas.
5. Trocar a cor em Ajustes → Seu carro: muda só a pintura.
6. Outro modelo de carro: volta a via original.
7. Ajustes → Fiesta → Placa do carro: digitar a placa; ela aparece no carro
   da estrada e nos ângulos de frente e de trás. Fechar e reabrir o app.
8. Câmera da estrada: trocar entre Alta, Perseguição e Lateral. Na Lateral,
   as rodas ficam borradas andando e nítidas paradas.
9. Andando: riscos de vento, mato, balizadores e postes passam na velocidade
   do carro, e o reflexo do poste corre pela lataria. Parado, tudo para.
   Anotar qualquer travada.

## Teste 19 — Paisagens e balanço (1.12.0)

1. Ajustes → Fiesta → Paisagem da estrada: trocar entre Noite, Neutra, Pôr do
   sol e Cidade neon. Repetir nas três câmeras. Fechar e reabrir o app: a
   escolha continua.
2. Andando em cada uma: nada pisca nem some de repente. Anotar em qual
   paisagem engasga (a Cidade neon é a mais pesada).
3. Pôr do sol: velocidade e dados da viagem continuam legíveis.
4. Frear: a frente do carro mergulha. Acelerar: a traseira abaixa. Parado: o
   carro não mexe.
5. À noite, conferir se o Pôr do sol e a Cidade neon incomodam a vista.

## Teste 20 — Estrada na tela inicial (1.12.2)

1. Tela inicial: o papel de parede aparece atrás da estrada e através do
   asfalto, sem moldura nem cantos. Repetir nas quatro paisagens.
2. Tocar na estrada: ela cresce e a cena inteira aparece aos poucos. Tocar de
   novo: volta para a peça.
3. Trocar o papel de parede por um claro: velocidade e viagem continuam legíveis.
4. Ligar o farol e frear: as luzes aparecem sobre o papel de parede.
5. Ajustes → Tela inicial → Interface → Cartões: Vidro e Foscos misturam a
   estrada; "Quanto aparecem" fecha o asfalto; Sólidos mostra a cena inteira.

## Teste 21 — Navegação e pista na rota (1.12.3)

1. Personalizar → Adicionar widget → Seu carro → Navegação. Sem rota, mostra
   só "Sem rota". Redimensionar do menor ao maior: nenhum texto cortado ao meio.
2. Começar uma rota no mapa do LiteDash ("Ir"): seta, distância e rua iguais às
   do cartão sobre o mapa. Na peça grande aparece "Depois" com a rua seguinte.
3. Sair da rota: a peça avisa e não mostra a seta antiga. Terminar a rota: volta
   para "Sem rota".
4. Peça Estrada com o Rocam, em rota: a mais de 150 m da manobra, pista reta;
   chegando perto, curva para o lado certo; passando, volta a reta sem pulo.
   Repetir nas três câmeras, com farol ligado e freando.
5. Rota pelo Maps ou Waze no Zlink: a pista fica reta e a peça, "Sem rota".
6. Anotar se a tela engasga durante a curva, principalmente na Cidade neon.
7. Simulação ligada, tela em pé e deitada: a faixa não cobre a barra de status;
   em Ajustes, aparece embaixo, sem cobrir o título.

## Teste 22 — Linha da rota no asfalto (1.12.4)

1. Com rota do mapa interno, a peça Estrada mostra a linha verde saindo da
   frente do carro. Na Perseguição, um rastro sai de baixo dele. Repetir nas
   três câmeras e nas quatro paisagens, na tela inicial e em tela cheia.
2. Chegando na manobra, a linha curva com a pista e as setas ficam mais fortes.
3. Terminar a rota, sair dela ou chegar: a linha some aos poucos.
4. Ajustes → Fiesta → Linha da rota na estrada: Desligada some na hora; fechar
   e reabrir o app mantém a escolha.
5. Sem rota, ou com Maps e Waze no Zlink: nenhuma linha.
6. Noite e Cidade neon, em tela cheia e andando: quando um poste passa, o
   reflexo corre pela lataria sem nenhum quadrado preto em volta do carro (1.12.5).

## Teste 23 — Nome próprio e música do Android Auto (1.12.6)

1. Instalar por cima: ajustes e tela continuam. Na abertura aparece o logo do
   FiestaStreet-OS, sem o traço e os pontos do LiteDash.
2. Em português, abrir Ajustes e as telas de música, mapa e atualização: o nome é
   FiestaStreet-OS. "LiteDash Connect" continua, porque é outro app.
3. Ajustes → Sobre: versão 1.12.6 e o crédito ao LiteDash.
4. Parado, com música tocando pelo Android Auto no Zlink: Ajustes → Fiesta →
   Diagnóstico da música. Trocar de música uma vez, tocar em Ler agora e mandar
   uma foto do resultado.
5. Com o LiteDash Connect no celular, música tocando pelo Zlink: o cartão mostra
   título, artista e capa. Pausar no celular: o nome continua no cartão.
6. Sem o Connect e sem nome vindo do Zlink: o cartão não inventa título.
7. Música de um app da própria central (Spotify, pendrive): o cartão funciona
   como antes.

## Teste 24 — Minimapa neon (1.12.7)

1. Adicionar widget → Seu carro → Minimapa neon. Do menor ao maior tamanho: nada
   cortado. Sem rota: só ruas e bússola. Sem GPS: o aviso de localização.
2. Rota no mapa do app: a linha neon segue a rua, com curva suave, e a distância
   aparece no alto. Parado, a luz para; andando, corre para a frente.
3. Ajustes → Fiesta → Rota neon: trocar entre Linha e Setas e entre as cores muda
   na hora, no minimapa e no asfalto. Fechar e reabrir: a escolha continua.
4. Virar várias vezes: o anel gira pelo lado curto e o N aponta para o norte.
5. Passageiro observando: anotar se engasga com o minimapa e a peça Estrada juntos.
6. Rota do Waze ou Maps pelo Zlink: nenhuma linha.
7. Ruas reais em volta, no tom da cor escolhida; avenidas mais claras e com brilho,
   rios e parques visíveis. Conferir se a distância mostrada (umas quadras na
   cidade, mais longe na estrada) está boa. Repetir sem internet, com o mapa baixado.

## Teste 25 — Cartões sobrepostos (1.12.7)

1. Segurar a tela para organizar e soltar um cartão em cima do outro: o outro não
   sai do lugar e o solto fica na frente. Fechar e reabrir o app: continua assim.
2. Tocar num cartão sobreposto e usar o botão das setas: troca quem fica na frente.
   Tocar de novo no da frente seleciona o de trás, mesmo todo coberto.
3. Mudar o tamanho por cima de outro cartão: a camada não muda.
4. Tela cheia: adicionar mais um widget entra no meio, na frente.
5. Com Cartões em Vidro ou Foscos: conferir se o texto de baixo não atrapalha.
6. Ajustes → Fiesta → Cartões sobrepostos → Desligado: arrastar volta a empurrar;
   o que já estava sobreposto continua até ser movido.

## Teste 26 — Alertas novos (1.12.8)

1. Parado, Ajustes → Fiesta → Alertas: tocar em **Testar** nos três. O cartão desce
   no topo por 6 segundos. Velocidade: só bipe. Temperatura e farol: bipe e voz.
2. Repetir num tema claro e num escuro: texto legível nos dois.
3. Mudar os limites, fechar e reabrir o app: continuam como ficaram.
4. Passageiro observando: 3 segundos acima do limite da cidade, um bipe e o cartão;
   repete a cada 30 segundos. Baixou, some. "Entendido" cala.
5. "Estou na estrada": passa a valer o outro limite. Parado 5 minutos, volta para cidade.
6. De dia, andar com o farol apagado: até três avisos. Acender: some na hora.
7. Uso normal por alguns dias: anotar qualquer alerta falso, com hora e o que apareceu.
8. Android Auto na frente com o ELM327 conectado: os bipes continuam, sem cartão.

## Teste 27 — Oficina (1.12.8)

1. Oficina → Saúde com o adaptador ligado: o Rocam aparece do alto, na cor escolhida,
   com faróis e lanternas acesos. Girar com o dedo: as luzes acompanham e a placa
   encaixa. Anotar se engasga.
2. Sem código de falha: "Tudo certo" e nenhum pisca.
3. Com código confirmado: os piscas piscam juntos, a peça fica marcada e o código
   aparece embaixo; tocar nele abre a aba de códigos.
4. Editar: tirar um sensor, adicionar outro e arrastar pela alça para mudar a ordem.
   Fechar e reabrir o app: continua igual. "Padrão" volta os de fábrica.
5. Escolher outro carro em Ajustes → Seu carro: ele aparece girando; conferir se as
   luzes caem no lugar. Sem internet na primeira vez, aparece sem luzes.
6. Conferir a tela sem o adaptador: carro, "Conecte o adaptador" e sensores com "—".

## Teste 28 — Minimapa transparente (1.12.9)

1. Tocar no Minimapa neon: troca entre Com anel e Transparente. Fechar e reabrir o
   app: continua como ficou. Em Ajustes → Fiesta → Rota neon, a mesma escolha.
2. Colocar o transparente por cima da Estrada: a cena aparece entre as ruas, sem
   retângulo nem corte nas bordas. Repetir nas quatro paisagens e num tema claro.
3. Com rota no mapa do app: linha fina na cor escolhida, começando na seta, e a
   distância embaixo. Sem rota: só as ruas e a seta.
4. Girar em curvas: o mapa gira e a seta aponta para a frente.
5. Passageiro observando: anotar se engasga com a Estrada atrás.
6. Organizar a tela: arrastar e mudar o tamanho funciona como nos outros cartões.

## Teste 29 — Painel Street (1.12.10)

1. Parado: Adicionar widget → Seu carro → Painel Street. Colocar por cima da Estrada
   e do papel de parede: o que está atrás aparece. Repetir num tema claro.
2. Ajustes → Fiesta → Painel Street: trocar Fundo, Efeitos e Cores e conferir na
   peça. Fechar e reabrir o app: continua como ficou.
3. Ligar a simulação: barras, arco, número e marcha mexem; o número treme na troca.
4. Colocar as suas velocidades de troca. Passageiro observando: a marcha acompanha
   ao subir e reduz um pouco abaixo da troca, sem ficar piscando.
5. Sem o adaptador: velocidade pelo GPS, RPM "—", combustível "—" ou "≈" se o nível
   manual estiver marcado. Com ele: anotar se RPM e combustível aparecem.
6. Depois de andar nas cinco marchas com o adaptador e a peça na tela, "Marcha pelo
   giro" vira Aprendida. Esticar uma marcha: o número não muda antes da troca. Em
   ponto morto, some depois de um segundo e meio. Se errar, tocar em Esquecer.
7. Passageiro observando: anotar se engasga com a Estrada e o mapa. Se sim, Efeitos
   em Leve.

## Teste 30 — Português, ajustes por widget, Estrada e mapinha (1.12.11)

1. Abrir o app sem internet: tudo em português, também em Adicionar widget. Se algo
   continuar em inglês ou espanhol, fotografar.
2. Organizar a tela e tocar num widget: a barra aparece do lado oposto. Trazer para
   frente, Enviar para trás, transparência e tamanho valem na hora. Fechar e reabrir.
3. Diminuir Música, Relógio, Velocímetro e Mapinha até o mínimo: nada cortado; o
   Velocímetro vira só o número.
4. Tocar na Estrada: abre em tela cheia com os cartões. Tocar em Organizar, mover,
   adicionar, remover, mudar a transparência, Pronto. Fechar e abrir: continua igual.
   A tela inicial não pode mudar junto. Um toque no vazio fecha.
5. Na Estrada, tocar na Música e no mapa grande e fechar: volta para a Estrada.
6. Segurar o mapinha: abre o mapa grande nas cores dele. Salvar um favorito (estrela no
   lugar), tocar na bolinha, criar a rota e tocar em Ir. Segurar num ponto do mapa também.
7. Ajustes → Fiesta → Rota neon → Transparente: mudar o degradê e conferir as bordas.
8. Simulação: a luz de freio apaga uns 2 segundos depois de cada freada. Parar no pico
   da temperatura: o cartão vermelho some na hora.
9. Ligar a central fria e esperar um alerta (ou Testar): a voz sai em até 15 segundos.
10. Passageiro observando: Estrada com mapinha e música, anotar se engasga.

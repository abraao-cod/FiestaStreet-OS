# Adaptação da ideia PopkaMaps para o FiestaStreet-OS

Data: 2026-12-19
Status: proposta visual e técnica, nada implementado ainda.

## Ideia central

Trazer o mapinha neon do PopkaMaps para o minimapa central da home do FiestaStreet-OS, mantendo a base leve do LiteDash e o visual limpo que o Abraão escolheu. Não é copiar o firmware ESP32, e sim recriar o conceito em Android/Compose, aproveitando o mapa offline OpenStreetMap que o LiteDash já usa na tela cheia.

Referência encontrada: PopaSpinka/PopkaStudio, licença MIT. O mapa do vídeo vive dentro desse projeto como camada GPS/PopkaMaps, feita para placas redondas AMOLED ESP32-S3. O código é embarcado e não roda direto na multimídia; a adaptação é de conceito, layout e comportamento.

## Como fica na home 1024x600

- Centro da home: minimapa retangular grande, escuro, com ruas em azul neon fino, rota em verde vivo e o Fiesta como seta/carrinho apontando para cima.
- Orientação heading-up: o mapa gira suavemente conforme a direção do carro; bússola N discreta no canto.
- Cartão de próxima curva no topo do minimapa, só quando houver rota interna ativa: seta, distância e nome da rua.
- Rodapé do minimapa: rua atual, velocidade e distância restante quando houver destino.
- Pastilha Arrefecimento sempre visível fora do mapa, sem depender do tema: âmbar a partir de 105 °C, vermelha com som/voz acima de 110 °C.
- Música continua na barra inferior e apps continuam acessíveis. Jarvis pequeno continua na home.
- Tela cluster continua sem minimapa, como decidido antes: velocidade/RPM no centro, combustível à esquerda, arrefecimento e voltagem à direita.

## Modos

1. Clássico: mapa escuro limpo, ruas cinza-azuladas, rota verde, pouca neon. Padrão.
2. Neon: azul forte estilo NFS/PopkaMaps, grade de ruas mais viva, HUD mais esportiva.
3. Roadster: preto e vermelho, pensado para noite; pode ligar automaticamente pelo sinal ILL que acende os LEDs dos botões da multimídia, com opção manual.
4. Livre: sem rota, sem cartão de curva; só ruas, rua atual, velocidade e bússola.
5. Racers: pontinhos coloridos andando pelo mapa, só como diversão em modo demonstração ou com o carro parado. Não usar dirigindo, para não distrair.

## Dados reais e limites

- Posição, direção e velocidade: GPS da multimídia/celular e velocidade OBD quando disponível, com suavização para o mapa não tremer.
- Rua atual: nome vindo do mapa offline OpenStreetMap do LiteDash, se a API interna expuser isso; se não expuser, buscar no dado OSM local ou deixar sem nome, nunca inventar.
- Rota e próxima curva: só quando a rota for interna do FiestaStreet-OS/LiteDash, por exemplo rota para Casa. Android Auto, Google Maps e Waze não entregam instrução de curva para o launcher; nesses casos o minimapa fica em modo Livre, sem fingir navegação.
- Sem GPS: mostrar último ponto conhecido com aviso discreto ou voltar ao minimapa ilustrativo atual, sem travar a home.

## Desempenho na multimídia

- Alvo: Essgoo 1024x600, Android 9, 4 GB RAM, Cortex-A53. Nada de blur pesado, sombra grande ou animação contínua desnecessária.
- Desenho vetorial em Canvas/Compose com ruas em cache, redesenho só quando posição, direção ou tema mudarem.
- Teto prático de 30 fps no minimapa; pausar quando a tela apagar, quando a câmera de ré abrir ou quando outra tela estiver na frente.
- Se o mapa real pesar, manter o minimapa ilustrativo atual só com a nova pele Neon/Roadster como etapa 1.

## Etapas validadas

1. Prévia visual 1024x600 da home com minimapa Neon, Clássico e Roadster para o Abraão aprovar antes de mexer no APK.
2. Nova pele do FiestaMinimap atual, sem mudar comportamento: cores, rota, bússola, cartão de curva demonstrativo desligado por padrão.
3. Posição e direção reais no minimapa, com rua atual quando o dado existir.
4. Rota interna para Casa com próxima curva e distância restante.
5. Temas Neon/Roadster/Livre e Racers só parado/demonstração.
6. Teste no carro parado, depois rodando em trajeto curto, conferindo fluidez, leitura ao sol e alerta de arrefecimento.

## Decisão pendente

Aprovar a prévia visual primeiro ou já aplicar a etapa 2, só a nova pele do minimapa, mantendo todo o resto igual.

## Correção do Abraão em 2026-12-19: é computador de bordo

A ideia principal não é só o minimapa bonito. É um computador de bordo do Fiesta, com o mapinha neon como apoio. A tela principal deve mostrar velocidade, RPM, marcha estimada, carga do motor, borboleta, arrefecimento, combustível, autonomia, consumo médio e instantâneo, bateria, temperatura de admissão, troca de óleo, viagem atual, tempo, velocidade média, gasto da viagem e odômetro. Avisos check engine e farol alto entram na barra superior e também como cartões de status quando ativos. O minimapa Neon/Roadster fica como tela secundária ou cartão expansível, sem roubar o foco dos dados do carro.

## Aprovação do conceito em 2026-12-19 23:13

Abraão aprovou o conceito ("Show isso msm"), observando que a prévia não tem nada a ver com o dash original. Portanto a implementação deve partir da home original do LiteDash mostrada no vídeo dele, preservando layout, mapa central, Rocam traseiro na estrada, pastilha Arrefecimento e música embaixo. Entram apenas: dados de computador de bordo, minimapa em estilo neon, e ícones check engine, farol alto e temperatura do arrefecimento. Sem Jarvis por enquanto e sem ABS, que foi enviado por engano. Ícone de temperatura: apagado normal, âmbar a partir de 105 °C, vermelho piscando acima de 110 °C.

## Correção do Abraão em 2026-12-19 23:17: minimapa só na vista do carro em movimento

"Mas o mine mapa é só naquela visao do carro em movimento". O minimapa neon não é cartão separado na home: aparece só na vista do carro em movimento (traseira do Rocam na estrada nativa), discreto. A home fica como computador de bordo em cima do dash original, com pastilha Arrefecimento, música embaixo e ícones check engine/farol alto/temperatura no topo. Conversa segue no chat principal; WhatsApp só para enviar mídias. Confirmação dele ("É isso mesmo?") ficou sem resposta naquela noite, e o próximo passo (implementar na home ou testar a 1.11.6 primeiro) também.

## Indicadores definidos pelo Abraão em 2026-12-19 23:36

- Remover o texto/pastilha "Arrefecimento — °C" do topo direito e usar indicadores por ícone.
- Estrada em movimento, com efeito de velocidade conforme o carro anda.
- Ícone de arrefecimento azul em temperatura normal e vermelho se passar de 110 °C. Atenção âmbar a partir de 105 °C permanece como etapa intermediária já aprovada antes.
- Ícone de gasolina mostrando o consumo instantâneo ao lado.
- Ícone de farol aparece quando o farol é ligado, pelo sinal ILL da multimídia.
- Alerta de segurança para ligar o farol se o carro passar de 5 km/h com o farol desligado: aviso visual em destaque e som/voz, encerrando quando o farol ligar ou a velocidade cair; repetir com intervalo para não virar cobrança contínua.

## Tela do carro na estrada definida em 2026-12-19 23:39

Mesmo esquema de indicadores, com o mapinha neon circular no lugar do círculo. A estrada deve dar sensação de que o carro está andando quando ele estiver em movimento, com faixas passando em velocidade proporcional à velocidade real, seguindo a lógica já definida do farol e da luz de freio. Na bomba de gasolina, mostrar autonomia, consumo médio e consumo instantâneo.

## Rotação da bomba e velocímetro de animais em 2026-12-19 23:44

Na bomba de gasolina, alternar a cada 3 segundos entre autonomia, consumo médio e consumo instantâneo, um por vez, com indicadores de página. Adicionar velocímetro no estilo da foto dos animais, funcionando de verdade com a velocidade real: ponteiro varrendo a escala de animais conforme os km/h, junto com o valor digital real em km/h.
- Widget do player de música nessa tela, com capa, título/artista, barra de progresso e botões anterior, pausar/tocar e próxima para pular de faixa sem sair da tela do carro.

# Testes no carro — FiestaStreet-OS v1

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

1. Abrir o FiestaStreet-OS: a tela inicial mostra o Jarvis pequeno.
2. Abrir o OBD e conectar no ELM327 pareado.
3. Esperado: Jarvis "pensando" até conectar, depois sonolento (motor frio).
4. Abrir Diagnóstico: anotar quais PIDs respondem (0x05, 0x2F, 0x0C, 0x0D…).
   PIDs sem resposta aparecem como "sem resposta" — isso é normal em clones
   de ELM327 e define o que entra no fallback manual.

## Teste 2 — carro parado, motor ligado

1. Deixar o motor esquentar e observar a temperatura subindo no destaque.
2. Confirmar: RPM e velocidade (0 km/h) ao vivo.
3. Testar o player de música (Spotify e música baixada) e a capa do álbum.
4. Testar a câmera de ré: engatar a ré e ver se a imagem abre em tela cheia.
   Se não abrir sozinha, usar o botão manual e anotar — o gatilho precisa
   ser ajustado.
5. Testar o minimapa: clicar e confirmar que abre o mapa em tela cheia com
   a rota de Casa e as recentes.

## Teste 3 — andando (só observar)

1. Rodar um trajeto conhecido e observar: temperatura estabilizada, consumo
   médio, nível de combustível e autonomia estimada.
2. Anotar a temperatura normal de cruzeiro do Fiesta — é ela que calibra os
   limites de 105/110/112 °C.
3. Confirmar que o histórico da viagem foi salvo (temp. máxima, consumo
   médio, km).
4. Testar o Zlink/Android Auto via Bluetooth durante o trajeto.

## Teste 4 — alerta (só se acontecer de verdade)

Se a temperatura passar de 110 °C, o esperado é: aviso visual + som + voz
do Jarvis, tudo junto. **Não force superaquecimento.** Se o alerta disparar
sem motivo, anote a temperatura real e o PID lido — pode ser leitura errada
do clone do ELM327.

## O que anotar e me mandar depois

- Quais PIDs responderam e quais não responderam.
- Temperatura normal andando e temperatura máxima registrada.
- Se a câmera de ré abriu sozinha ou só pelo botão.
- Se o Zlink conectou normalmente com o FiestaStreet-OS como launcher.
- Qualquer travamento ou lentidão (a multimídia tem 4 GB de RAM e CPU A53).

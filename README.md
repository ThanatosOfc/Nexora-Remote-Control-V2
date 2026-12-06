# Nexora Remote Control

Aplicativo Android independente para controlar dispositivos Roku compatíveis pela rede local, usando SSDP e o protocolo público Roku ECP. Identidade visual Premium Dark em preto, grafite e roxo.

## O que está incluído

- Descoberta automática de dispositivos Roku por SSDP.
- Conexão manual por IP/hostname.
- Salvamento e reconexão da última TV.
- Controle direcional com `keydown`/`keyup` para permitir manter as setas pressionadas.
- Home, Back, Info e Power Off.
- Volume +, volume -, mute.
- Canal + e canal -.
- Play/Pause, retroceder, avançar e replay.
- Teclado para enviar texto a um campo ativo na TV, além de Backspace e Enter.
- Entrada por voz do Android, convertida em texto para envio à TV.
- Lista de aplicativos instalados e abertura de aplicativos.
- Touchpad por gestos.
- Entradas HDMI 1–4, TV/Antena e AV, para modelos compatíveis.
- Find Remote, somente quando a TV anuncia suporte.
- Detalhes do modelo, IP, número de série e recursos anunciados.

## O que não foi incluído intencionalmente

O Nexora não apresenta controles que não foi possível implementar com segurança e confiabilidade usando o protocolo público:

- Private Listening/áudio privado: exige um fluxo de áudio/sessão específico, não apenas ECP.
- Guia EPG/Live TV Guide: depende de dados/serviços de programação fora do ECP básico.
- Busca Roku pelo comando `Search`: descontinuado a partir do Roku OS 12.0.
- Teclado numérico e botões coloridos: os nomes de comando encontrados em outras implementações não são parte da lista universal documentada de teclas ECP.
- Ligar a TV desligada: não há comando ECP universal de `PowerOn` documentado. O Nexora oferece `PowerOff` em dispositivos compatíveis.

Consulte `ANALISE_APK_ORIGINAL.md` para a comparação com o app enviado e os limites da análise.

## Requisitos para usar

- Android 8.0 (API 26) ou superior.
- Celular e Roku na mesma rede local/Wi-Fi.
- A TV precisa permitir comunicação local ECP.
- Em Roku OS 14.1 ou superior, habilite `Settings > System > Advanced system settings > Control by mobile apps > Enabled` (o caminho pode variar por modelo/idioma).
- Alguns comandos só funcionam em Roku TV ou em modelos específicos.

O roteador precisa permitir descoberta multicast SSDP. Se a busca automática não localizar a TV, use a conexão manual pelo IP.

## Gerar APK pelo GitHub Actions

O repositório contém `.github/workflows/android.yml`. O workflow instala JDK 17, Android SDK 35 e Gradle 8.9, compila o APK Debug e publica o resultado como artefato.

1. Baixe e extraia o ZIP do projeto.
2. Crie um repositório vazio no GitHub.
3. Envie **o conteúdo da pasta `NexoraRemote`** para a raiz do repositório. A pasta `.github` precisa ser enviada também.
4. Faça o primeiro commit na branch `main`.
5. Abra a aba **Actions** do repositório.
6. Entre em `Build Nexora Android APK` e aguarde o workflow terminar.
7. Abra a execução concluída e baixe o artefato `Nexora-Remote-Control-debug`.
8. Extraia o artefato. O arquivo instalável é `app-debug.apk`.

O workflow também é executado automaticamente em cada push e pull request para `main` ou `master`. Também pode ser iniciado em **Actions > Build Nexora Android APK > Run workflow**.

## Configuração de build

- Android Gradle Plugin: 8.7.3
- Gradle: 8.9
- Kotlin Android Plugin: 2.0.21
- JDK: 17
- Compile SDK: 35
- Target SDK: 35
- Min SDK: 26

## Estrutura

- `app/src/main/java/com/nexora/remote/MainActivity.kt`: interface, ações, conexão e interação.
- `app/src/main/java/com/nexora/remote/RokuClient.kt`: descoberta SSDP, consultas e comandos ECP.
- `app/src/main/AndroidManifest.xml`: permissões de rede e Activity.
- `.github/workflows/android.yml`: compilação automática no GitHub Actions.

## Avisos importantes

- Este projeto é código-fonte e workflow de compilação. O APK só será considerado gerado depois que o GitHub Actions concluir com sucesso.
- Ainda é necessário testar os comandos em uma Roku real. A aceitação de comandos varia por modelo, firmware, tipo de dispositivo e configuração de rede.
- Se `query/device-info` funcionar, mas os botões não responderem, confira a configuração `Control by mobile apps`.
- O protocolo usa HTTP local na porta TCP 8060. A descoberta usa SSDP multicast UDP na porta 1900.

## Referência

Roku Developer, External Control Protocol: https://developer.roku.com/dev/docs/external-control-api

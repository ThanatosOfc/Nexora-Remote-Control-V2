# Análise técnica do aplicativo enviado

## Material analisado

Arquivo recebido: `Roku.Remote.v.14.3.0.12101700.b.324.minSDK32.Clone.apks`.

O arquivo é um conjunto APKs dividido, com `base.apk`, configuração ARM64, recursos de densidade xhdpi e recursos em português. O contêiner informa versão `14.3.0.12101700`, build `324` e pacote `com.roku.remotf`.

O APK principal contém 16 arquivos DEX. Os nomes de classes, strings e recursos mostram uso de Kotlin e Jetpack Compose, além de módulos de comunicação ECP, gerenciamento de dispositivos, áudio remoto, widgets e interfaces de controle.

## Nomes de recursos e elementos localizados

Os nomes abaixo foram encontrados nas strings dos DEX/recursos. Eles são nomes simbólicos de recursos, não os valores inteiros de `R.id`.

### Controles remotos

- `remote_power`
- `remote_home`
- `remote_back`
- `remote_info`
- `remote_up`
- `remote_down`
- `remote_left`
- `remote_right`
- `remote_ok`
- `remote_volume_up`
- `remote_volume_down`
- `remote_volume_mute`
- `remote_channel_up`
- `remote_channel_down`
- `remote_play`
- `remote_rewind`
- `remote_forward`
- `remote_replay`
- `remote_guide`
- `remote_live_tv_guide`
- `remote_keyboard`
- `remote_keypad`
- `remote_type`
- `remote_type_swipe`
- `remote_type_traditional`

### Recursos gráficos localizados

- `ic_home_remote_button`
- `ic_back_remote_button`
- `ic_play_pause_remote_button`
- `ic_rewind_remote_button`
- `ic_ff_remote_button`
- `ic_replay_remote_button`
- `ic_volume_up_remote_button`
- `ic_volume_down_remote_button`
- `ic_mute_remote_button`
- `ic_options_remote_button`
- `ic_guide_remote_button`
- `ic_live_tv_guide_remote_button`
- `ic_voice_button_remote`
- `ic_private_listening_remote_button`
- `ic_keyboard_remote`
- `ic_search_remote_button`
- `ic_settings_remote_button`
- `ic_remote_finder`

### Componentes e classes identificados por nome

- `RemoteViewModel`
- `onRemoteButtonKeyDown`
- `onRemoteButtonKeyUp`
- `RemoteButtonOnKeyPress`
- `RemoteButtonOnKeyDown`
- `RemoteButtonOnKeyUp`
- `sendRemoteEcpEvent`
- `createRemoteCommand`
- `DeviceManager`
- `DeviceManagerImpl`
- `DeviceInfo`
- `ECPNotificationPublisher`
- `ECPNotificationHandler`
- `sendWakeUpMulticast`

Os nomes indicam uma separação entre estado do dispositivo, eventos de controle e comunicação ECP. O app também contém referências a recursos de áudio privado e localizador de controle.

## Limites da engenharia reversa

- A extração de strings e nomes de recursos não recupera, por si só, o código-fonte Kotlin original.
- Não foi possível confirmar todos os valores inteiros de `R.id` a partir deste ambiente.
- Como boa parte da interface é Compose, alguns controles são criados em tempo de execução e não possuem um ID XML tradicional.
- A presença de um nome de recurso não prova que a função esteja disponível em todos os modelos Roku.
- Não foi possível reproduzir os serviços proprietários, autenticação ou transporte de áudio privado do aplicativo original.

## Decisões de implementação no Nexora

O Nexora foi refeito como aplicativo Android independente. Não reutiliza código compilado, ícones proprietários, endpoints privados ou bibliotecas do app analisado.

### Funções implementadas com o protocolo público ECP

- Descoberta local por SSDP (`239.255.255.250:1900`, `ST: roku:ecp`).
- Conexão manual por IP/host.
- Consulta de informações do dispositivo (`/query/device-info`).
- Navegação: `Up`, `Down`, `Left`, `Right`, `Select`, `Home`, `Back`, `Info`.
- Reprodução: `Rev`, `Fwd`, `Play`, `InstantReplay`.
- Volume: `VolumeDown`, `VolumeMute`, `VolumeUp`.
- Canais: `ChannelDown`, `ChannelUp`.
- Energia: `PowerOff`.
- Entradas: `InputTuner`, `InputHDMI1` a `InputHDMI4`, `InputAV1`.
- Localizador do controle (`FindRemote`), somente quando o dispositivo anuncia suporte.
- Consulta dos aplicativos instalados (`/query/apps`) e abertura (`/launch/{appId}`).
- Envio de texto via `Lit_` em campos de texto ativos.
- Teclas `Backspace` e `Enter` no teclado Nexora.
- Pressionamento e soltura de teclas direcionais via `keydown`/`keyup`.
- Touchpad por gestos com deslize e toque.
- Persistência local do último dispositivo conectado.

### Funções deliberadamente não incluídas

- **Private Listening / áudio privado:** não é um simples comando ECP. Exige fluxo de áudio e mecanismos de sessão específicos que não foram reconstruídos de forma confiável. O Nexora não exibe um botão falso para isso.
- **Guia EPG / Live TV Guide:** os nomes existem no app analisado, mas a grade de programação depende de dados e serviços adicionais que não são fornecidos pelo ECP público básico.
- **Busca Roku por `Search`:** a documentação oficial informa que esse comando foi descontinuado a partir do Roku OS 12.0.
- **Teclado numérico e botões coloridos:** os comandos `NumberPad*` e `NumberPadRed/Green/Yellow/Blue` não fazem parte da lista de teclas ECP documentada para controle geral. Não foram adicionados como se fossem universais.
- **Ligar a TV (`PowerOn`):** a documentação de ECP consultada documenta `PowerOff` para dispositivos compatíveis, mas não um comando universal de ligar. Por isso o Nexora não promete ligar uma TV desligada.

## Documentação técnica consultada

- Roku Developer, External Control Protocol: https://developer.roku.com/dev/docs/external-control-api

A documentação descreve SSDP, ECP HTTP na porta 8060, comandos de teclas, consulta de dispositivo, lista de aplicativos e a exigência de habilitar “Control by mobile apps” em dispositivos com Roku OS 14.1 ou superior.

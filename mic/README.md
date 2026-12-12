# SoH Microfone para Android ARM64

Variante experimental com identificador com.dishii.soh.microfone para o usuário principal do Android (armazenamento em /storage/emulated/0/SOH-Microfone). Configure o jogo nessa pasta com sua própria cópia compatível. O aplicativo mantém o pedido de acesso a arquivos do port Android. A separação das pastas depende do código, pois essa permissão permite acesso amplo.

Abra a ocarina em jogo e permita o microfone. Use fones para evitar retorno. Toque uma melodia por vez e faça uma pausa curta entre notas repetidas. A captura usa PCM mono a 48 kHz em primeiro plano. O áudio fica na memória. Uma sequência reconhecida é reproduzida pelos controles do jogo, que valida as músicas permitidas. Após tocar manualmente, feche e reabra a ocarina. Se negou o acesso, ative o microfone nas configurações do app.

A versão experimental não inclui o diálogo do Windows para frases ambíguas. Teste as 12 músicas com um instrumento real e confira pausa, retorno ao jogo, recusa de permissão e controles manuais. A assinatura de teste gerada pelo CI pode mudar entre compilações.

## Origem e testes

Arquivos em src, include e tests copiados de [fabricioply/ocarina-oot-n64](https://github.com/fabricioply/ocarina-oot-n64/tree/765de3411945ed4959d4c2acc12d09746315bf99/shared/real_instrument), GPLv3, licença em LICENSE. A integração Android é experimental. Execute bash mic/test.sh no Linux com g++ e JDK. O teste de integração simula a leitura JNI de áudio sintético e verifica as notas enviadas ao jogo.

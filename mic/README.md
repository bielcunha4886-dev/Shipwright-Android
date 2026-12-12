# SoH Microfone para Android ARM64

A mic3 usa a base [Waterdish v9.0.2P2](https://github.com/Waterdish/Shipwright-Android/releases/tag/v9.0.2P2), publicada como 9.0.2 dentro do APK. O [port 9.2.3 de please-be-nice](https://github.com/please-be-nice/Shipwright-android/releases/tag/v9.2.3-android.4.3) usa soh.o2r e tem outra base de código. Os dois declaram com.dishii.soh. O SoH Microfone usa com.dishii.soh.microfone.

O Android fornece a pasta Android/data/com.dishii.soh.microfone/files/ por getExternalFilesDir(null). O jogo obtém o mesmo caminho pelo SDL. Escolha sua própria ROM compatível pelo seletor do Android. O app não pede acesso geral aos arquivos e não migra dados das pastas SOH ou SOH-Microfone. A desinstalação ou a limpeza dos dados do app pode apagar os saves dessa variante. O Android pode restringir o acesso de gerenciadores de arquivos a essa pasta.

Abra a ocarina em jogo e permita o microfone. Use fones para evitar retorno. Toque uma melodia por vez e faça uma pausa curta entre notas repetidas. A captura usa PCM mono a 48 kHz em primeiro plano. O áudio fica na memória. Uma sequência reconhecida é reproduzida pelos controles do jogo, que valida as músicas permitidas. Após tocar manualmente, feche e reabra a ocarina. Se negou o acesso, ative o microfone nas configurações do app.

A versão experimental não inclui o diálogo do Windows para frases ambíguas. Teste as 12 músicas com um instrumento real e confira pausa, retorno ao jogo, recusa de permissão e controles manuais. A assinatura de teste gerada pelo CI pode mudar entre compilações.

## Origem e testes

Arquivos em src, include e tests copiados de [fabricioply/ocarina-oot-n64](https://github.com/fabricioply/ocarina-oot-n64/tree/765de3411945ed4959d4c2acc12d09746315bf99/shared/real_instrument), GPLv3, licença em LICENSE. A integração Android é experimental. Execute bash mic/test.sh no Linux com g++ e JDK. O teste de integração simula a leitura JNI de áudio sintético e verifica as notas enviadas ao jogo.

# SoH Microfone para Android ARM64

A mic4 usa a base [Waterdish v9.0.2P2](https://github.com/Waterdish/Shipwright-Android/releases/tag/v9.0.2P2), publicada como 9.0.2 dentro do APK. O [port 9.2.3 de please-be-nice](https://github.com/please-be-nice/Shipwright-android/releases/tag/v9.2.3-android.4.3) usa soh.o2r e tem outra base de código. Os dois declaram com.dishii.soh. O SoH Microfone usa com.dishii.soh.microfone.

O Android fornece a pasta Android/data/com.dishii.soh.microfone/files/ por getExternalFilesDir(null). O jogo obtém o mesmo caminho pelo SDL. Escolha sua própria ROM compatível pelo seletor do Android. O app não pede acesso geral aos arquivos e não migra dados das pastas SOH ou SOH-Microfone. A desinstalação ou a limpeza dos dados do app pode apagar os saves dessa variante. O Android pode restringir o acesso de gerenciadores de arquivos a essa pasta.

## Painel de microfone

Toque em **♪ Microfone** na parte superior da tela e no botão central **Ativar microfone**. A permissão é solicitada ao tocar no botão, se necessária. Fora da ocarina, o teste livre dura até um minuto e mostra volume, nota e melodias sem enviar comandos para Link. Na tela da ocarina, o painel abre e a indicação **Ouvindo** confirma o modo de jogo após a leitura de amostras. Solte os botões de nota para retomar a escuta. A melodia detectada é reproduzida pelos comandos do jogo, que decide se a música está disponível.

Use fones para evitar retorno. Toque uma nota de cada vez e separe notas repetidas. Toque em **Ganho** para alternar entre quatro sensibilidades. A barra mede o sinal de entrada antes do ganho. Se aparecer **Teste** com a ocarina equipada, o áudio chegou, mas o jogo não entrou no modo de entrada esperado. Se a barra ficar vazia, verifique o acesso ao microfone e se outro aplicativo o está usando.

A captura começa apenas pelo botão. Desligue pelo botão central ou recolha o painel. Guardar a ocarina ou sair do aplicativo também interrompe a captura. A entrada usa áudio mono a 48 ou 44,1 kHz e tenta outra configuração se a leitura falhar ou só fornecer zeros. O áudio é processado em memória, sem gravação em arquivo.

A versão experimental não inclui o diálogo do Windows para frases ambíguas. Teste as 12 músicas com um instrumento real e confira pausa, retorno ao jogo, recusa de permissão e controles manuais. A assinatura de teste gerada pelo CI pode mudar entre compilações.

## Origem e testes

Arquivos em src, include e tests copiados de [fabricioply/ocarina-oot-n64](https://github.com/fabricioply/ocarina-oot-n64/tree/765de3411945ed4959d4c2acc12d09746315bf99/shared/real_instrument), GPLv3, licença em LICENSE. A integração Android é experimental. Execute bash mic/test.sh no Linux com g++ e JDK. O teste de integração simula a leitura JNI de áudio sintético e verifica as notas enviadas ao jogo.

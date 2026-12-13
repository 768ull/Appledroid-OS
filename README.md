# Appledroid OS

**Appledroid OS 0.1.0 — primeira prévia Android**

O Appledroid OS é um projeto experimental de interface para Android. A proposta é combinar uma apresentação visual coesa e simples, inspirada na clareza do iOS, com a flexibilidade e a abertura do Android.

## O que esta primeira versão já traz

- Tela inicial própria em tela cheia, com relógio e data.
- Biblioteca de aplicativos com atalhos nativos do Android.
- Central de Controle com atalhos para Wi-Fi, Bluetooth e configurações do dispositivo.
- Controle de brilho da janela do aplicativo.
- Alternância entre aparência clara e escura e modo de foco da interface.
- Ajustes e tela Sobre com identificação da versão.
- Ícone adaptável próprio e interface em português.

## Limite técnico importante

Esta entrega é um **APK de interface/shell experimental**, executado sobre o Android. Um APK comum não substitui o kernel, os serviços do sistema, a tela de inicialização ou os componentes proprietários do iOS. O Appledroid OS poderá evoluir para uma experiência de launcher mais profunda, mas continua dependendo do Android do aparelho.

## Compilação

O workflow Android Test APK compila o APK de teste em cada atualização da branch main. O arquivo também é anexado a uma versão de pré-lançamento em Releases.

- Pacote de teste: com.appledroid.os.test
- Versão: 0.1.0-test
- Android mínimo: 8.0 (API 26)
- APK de teste: compilação debug assinada automaticamente pelo Android Gradle Plugin.

## Teste no telefone

Instale o APK de teste, abra Appledroid OS e experimente:
1. Toque em Central de Controle ou deslize de cima para baixo.
2. Toque nos atalhos Wi-Fi e Bluetooth para abrir as configurações nativas do Android.
3. Ajuste o brilho ou alterne o tema e o modo de foco.
4. Toque nos aplicativos da tela inicial para abrir os aplicativos compatíveis instalados no telefone.
5. Abra a Biblioteca deslizando de baixo para cima ou tocando na barra de pesquisa.

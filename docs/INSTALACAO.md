# Instalação — Smart Reader

## Requisitos

- Android 8.0 (API 26) ou superior
- ~100 MB livres (o app inclui OCR e player de áudio)
- Para usar Google Drive: conta Google e conexão com a internet

## Instalar o APK

1. Baixe o arquivo `smart-reader-*.apk` (GitHub Releases ou artefato do CI).
2. Toque no arquivo baixado na notificação ou no Gerenciador de arquivos.
3. O Android mostrará: **"Por segurança, seu celular não permite instalar
   apps desconhecidos desta origem"**.
   - Toque em **Configurações** → ative **Permitir desta origem** (o app que
     está pedindo, ex.: Gerenciador de Arquivos ou Chrome).
   - Toque em **Voltar** → **Instalar**.
4. Abra o Smart Reader.

> O Smart Reader **nunca** instala nada em segundo plano. Atualizações sempre
> passam por essa confirmação do Android.

## Primeiros passos

1. Na tela inicial, toque em **Importar arquivos**.
2. Escolha um ou vários documentos (PDF, EPUB, DOCX, TXT...).
3. O app identifica o formato automaticamente, gera a capa e adiciona à
   biblioteca. Duplicados são bloqueados automaticamente.

## Configurar Google Drive (opcional)

O Drive exige um **OAuth Client ID** próprio (as credenciais não podem ser
redistribuídas com o app):

1. Acesse o [Google Cloud Console](https://console.cloud.google.com/) e crie
   um projeto.
2. Ative a **Google Drive API**.
3. Em **Credenciais → Criar credenciais → ID de cliente OAuth**, crie um
   cliente do tipo **Aplicativo Android**:
   - Pacote: `com.smartreader.app`
   - SHA-1 do certificado de assinatura (debug):
     ```powershell
     keytool -list -v -keystore "$env:USERPROFILE\.android\debug.keystore" -alias androiddebugkey -storepass android | Select-String "SHA1"
     ```
4. Copie o Client ID gerado (termina em `.apps.googleusercontent.com`).
5. Edite `app/src/main/res/values/strings.xml`:
   ```xml
   <string name="google_oauth_client_id">SEU_CLIENT_ID.apps.googleusercontent.com</string>
   ```
6. Reinstale o app e toque em **Drive → Conectar**.

## Assinar o release (opcional)

Para publicar no GitHub Releases:

```powershell
keytool -genkeypair -v -keystore release.keystore -alias smartreader `
  -keyalg RSA -keysize 2048 -validity 10000
```

Depois, crie `keystore.properties` na raiz do projeto:

```properties
storeFile=C:/caminho/release.keystore
storePassword=SUA_SENHA
keyAlias=smartreader
keyPassword=SUA_SENHA
```

O `build.gradle.kts` já lê esse arquivo quando presente e assina o release.

## Build a partir do código

Requisitos: JDK 17, Android SDK (platform 36), Gradle 8.13.

```powershell
.\gradlew.bat :app:assembleDebug      # APK de debug
.\gradlew.bat :app:testDebugUnitTest  # testes
.\gradlew.bat :app:assembleRelease    # release (com keystore)
```

## Solução de problemas

| Problema | Solução |
|---|---|
| "App bloqueado pelo Play Protect" | Toque em **Mais detalhes** → **Instalar mesmo assim** (o app é de fonte aberta, verifique o código) |
| Livro não abre | Toque nele em **Detalhes** → o formato é listado; formatos legados (DOC/PPT/XLS) usam visualização compatível |
| Narração sem voz pt-BR | Instale/ative o pacote de voz do Google (Configurações → Idioma → Texto para fala) |
| Drive não conecta | Confira o OAuth Client ID e o SHA-1 do certificado |

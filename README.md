# Token Device Demo

**Do QR Code ao acesso protegido: veja como um código temporário pode dar origem a uma sessão JWT.**

Demonstração acadêmica em Java e Spring Boot sobre tokens e autenticação por dispositivos. A interface acompanha uma conta fixa de teste, o vínculo de um autenticador TOTP e o uso do token emitido para acessar endpoints protegidos.

[Executar](#executar) · [Roteiro](#roteiro-da-demonstração) · [API](#api) · [Arquitetura](#arquitetura) · [Limites](#limites-de-segurança-da-demonstração)

## O que a aplicação demonstra

| Etapa | Implementação |
| --- | --- |
| Vínculo | Geração de segredo e QR `otpauth://totp/...` para um autenticador compatível. |
| Verificação | TOTP de seis dígitos, intervalos de 30 segundos e tolerância de uma janela anterior/posterior. |
| Controle de repetição | Registro do time-step utilizado e rejeição de seu reuso imediato. |
| Sessão | JWT HS256 com expiração de dez minutos. |
| Acesso | Filtro de autenticação e envio de `Authorization: Bearer <jwt>`. |
| Dispositivos | Listagem e revogação para impedir novos logins TOTP daquele dispositivo. |

A validação TOTP descrita no projeto usa HMAC-SHA1. O fluxo é didático e mantém dados em memória; não é um sistema completo de identidade.

## Executar

Requisitos: **JDK 21** e Maven. A base declarada em [pom.xml](pom.xml) utiliza Spring Boot 3.5.13, JJWT, ZXing e Spring Security.

```bash
git clone https://github.com/dlr-1337/token-device-demo.git
cd token-device-demo
mvn clean spring-boot:run
```

Há também um wrapper simples no projeto; no Windows, `.\mvnw.cmd clean spring-boot:run`. Abra **http://localhost:8080**.

Para compilar e executar os testes disponíveis:

```bash
mvn clean package
mvn test
```

## Roteiro da demonstração

Na página inicial, gere um QR para a conta didática `otavio` e escaneie com um aplicativo autenticador. Digite o código vigente e selecione **Validar TOTP e gerar JWT**.

Inspecione header, payload e expiração na interface. Em seguida, acesse `/api/me` com o token: a requisição usa agora o JWT, não o código TOTP. Liste os dispositivos, revogue o dispositivo usado e tente uma nova autenticação com ele para observar a recusa.

A página **`/totp`** oferece um autenticador de laboratório no navegador, com leitura de QR por `jsQR` via CDN e cálculo local por Web Crypto. Utilize somente segredos de teste nessa página.

## API

| Método | Endpoint | Acesso e finalidade |
| --- | --- | --- |
| `POST` | `/api/devices/enroll` | Público; cria o dispositivo e seu QR. |
| `POST` | `/api/auth/verify-totp` | Público; verifica o código e emite JWT. |
| `GET` | `/api/me` | JWT; consulta a sessão didática. |
| `GET` | `/api/devices` | JWT; lista dispositivos. |
| `POST` | `/api/devices/{deviceId}/revoke` | JWT; revoga o dispositivo. |

Exemplo de vínculo:

```json
{"username":"otavio","deviceName":"Autenticador de teste"}
```

Para verificar, envie o `deviceId` retornado e o código atual do seu autenticador:

```json
{"username":"otavio","deviceId":"ID_RETORNADO_NO_VINCULO","code":"CODIGO_ATUAL","trustDevice":true}
```

Os valores em maiúsculas são placeholders, não credenciais utilizáveis.

## Arquitetura

![Diagrama do fluxo de código já incluído na documentação](docs/assets/diagrama-fluxo-codigo.png)

O [AuthService](src/main/java/com/example/tokendevicedemo/auth/AuthService.java) valida a conta, o dispositivo, o vínculo e a revogação antes de verificar TOTP e emitir o JWT. Os pacotes `device`, `totp`, `auth` e `security` separam essas responsabilidades. O frontend HTML/CSS/JavaScript é servido pelo próprio Spring Boot.

A explicação expandida está na [apostila em Markdown](docs/apostila-token-device-demo.md) e em sua [versão PDF](docs/apostila-token-device-demo.pdf).

## Limites de segurança da demonstração

O vínculo é público e a conta é fixa: não use este fluxo como cadastro seguro de autenticadores para contas reais. A chave de assinatura está fixa na configuração de laboratório. O JWT permanece em memória JavaScript, sem `localStorage`; os dispositivos desaparecem ao reiniciar o servidor.

**Revogar o dispositivo não invalida JWTs já emitidos:** eles permanecem sujeitos à sua expiração. Esta implementação também não inclui senha, recuperação de conta, OAuth, OpenID Connect, SSO, WebAuthn/FIDO2, biometria ou banco de dados.

Use apenas dados e segredos descartáveis durante apresentações. Não publique QR Codes ou tokens de contas reais em prints.

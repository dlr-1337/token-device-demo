# Token Device Demo

Projeto didatico para uma apresentacao de 7 minutos sobre **tokens e autenticacao por dispositivos**.

A demo mostra uma conta fixa (`otavio`), um dispositivo autenticador TOTP, a emissao de um JWT apos validar o codigo e o acesso a rotas protegidas com `Authorization: Bearer <jwt>`.

## O que esta incluido

- Vinculacao de dispositivo TOTP em memoria.
- QR Code `otpauth://totp/...` compativel com Google Authenticator, Microsoft Authenticator, Authy, 2FAS e similares.
- Validacao TOTP baseada em RFC 6238: HMAC-SHA1, 6 digitos, janela de 30 segundos e tolerancia de `-1, 0, +1` janela.
- Bloqueio de reuso do mesmo time-step TOTP.
- JWT HS256 com expiracao de 10 minutos.
- Filtro JWT proprio com Spring Security 6.
- Listagem e revogacao de dispositivos.
- Front-end simples em HTML, CSS e JavaScript puro servido pelo Spring Boot.

## O que nao faz parte da demo

Esta demonstracao nao implementa OAuth 2.0, OpenID Connect, SSO, WebAuthn/FIDO2, biometria, certificados digitais, banco de dados, cadastro de usuarios, recuperacao de senha ou autenticacao por senha.

## Como executar

Com Maven instalado:

```powershell
mvn clean spring-boot:run
```

No ambiente Windows deste projeto, tambem ha um wrapper simples:

```powershell
.\mvnw.cmd clean spring-boot:run
```

Para compilar:

```powershell
mvn clean package
```

ou:

```powershell
.\mvnw.cmd clean package
```

Depois abra:

```text
http://localhost:8080
```

## Roteiro da demonstracao

1. Abrir `http://localhost:8080`.
2. Clicar em **Gerar QR Code**.
3. Escanear o QR Code com um app autenticador.
4. Digitar o codigo TOTP atual.
5. Clicar em **Validar TOTP e gerar JWT**.
6. Mostrar o JWT decodificado na tela: header, payload, signature e expiracao.
7. Clicar em **Acessar /api/me com JWT**.
8. Explicar que agora o acesso usa JWT, nao mais o TOTP.
9. Listar dispositivos.
10. Revogar o dispositivo.
11. Tentar validar novamente com codigo do dispositivo revogado e mostrar a falha.

## Autenticador didatico no navegador

A pagina `/totp` simula um app autenticador para fins didaticos. Ela le uma imagem do QR Code usando `jsQR` via CDN e calcula o TOTP localmente no navegador com Web Crypto.

## Fluxo da arquitetura

```text
App autenticador <-- QR Code/segredo --> Servidor Spring Boot
          |
          v
Codigo TOTP de 6 digitos
          |
          v
POST /api/auth/verify-totp
          |
          v
JWT de 10 minutos
          |
          v
GET /api/me com Authorization: Bearer <jwt>
```

## Endpoints

### `POST /api/devices/enroll`

Publico. Gera o segredo Base32, monta a URI `otpauth`, cria o QR Code e salva o dispositivo em memoria.

```json
{
  "username": "otavio",
  "deviceName": "Celular do Otávio"
}
```

### `POST /api/auth/verify-totp`

Publico. Valida o codigo TOTP do dispositivo e emite o JWT.

```json
{
  "username": "otavio",
  "deviceId": "...",
  "code": "123456",
  "trustDevice": true
}
```

### `GET /api/me`

Protegido por JWT. Retorna os dados didaticos da sessao autenticada.

### `GET /api/devices`

Protegido por JWT. Lista os dispositivos vinculados.

### `POST /api/devices/{deviceId}/revoke`

Protegido por JWT. Revoga o dispositivo. Novas tentativas de login TOTP com esse `deviceId` serao rejeitadas.

## Observacoes de seguranca didatica

- O JWT fica somente em uma variavel JavaScript em memoria. A demo nao usa `localStorage`.
- A chave HS256 esta fixa em `application.yml` apenas para demonstracao local.
- Em producao, a chave deve vir de variavel de ambiente ou cofre de segredo.
- A revogacao bloqueia novos logins TOTP, mas nao invalida retroativamente JWTs ja emitidos. O JWT expira sozinho em ate 10 minutos.
- Nao ha banco de dados: ao reiniciar a aplicacao, todos os dispositivos somem.

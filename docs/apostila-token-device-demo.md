# Token Device Demo

## Apostila de estudos: tokens e autenticação por dispositivos

Esta apostila foi feita para você ficar seguro para apresentar e defender o código do projeto `token-device-demo`. Ela explica o que acontece no navegador, no backend Spring Boot, na validação TOTP, na emissão do JWT e na proteção das rotas.

> Conceito-chave: esta demo não tenta provar "quem é a pessoa" por senha. Ela demonstra posse de um dispositivo autenticador: quem escaneou o QR Code tem o segredo compartilhado e consegue gerar códigos TOTP válidos.

## 1. Visão geral da demo

O projeto mostra um fluxo de autenticação em duas fases:

1. O servidor vincula um dispositivo autenticador gerando um segredo TOTP.
2. O usuário escaneia o QR Code com um app autenticador.
3. O app autenticador gera um código TOTP de 6 dígitos.
4. O backend valida o código TOTP.
5. Se o código estiver correto, o backend emite um JWT.
6. O frontend usa o JWT no header `Authorization: Bearer <jwt>`.
7. O backend libera rotas protegidas enquanto o JWT estiver válido.
8. Um dispositivo pode ser revogado para bloquear novos logins TOTP.

Esta é uma demo local, didática e propositalmente enxuta. O usuário é fixo:

```text
username: otavio
```

O foco não é senha, banco de dados ou cadastro. O foco é: dispositivo autenticador + TOTP + JWT.

## 2. O que não entra no escopo

É importante saber defender o que a demo não faz, porque isso mostra domínio do tema.

| Tema fora do escopo | Por que não foi implementado |
| --- | --- |
| OAuth 2.0 | OAuth é autorização delegada, geralmente para permitir que uma aplicação acesse recursos em nome de alguém. A demo não precisa disso. |
| OpenID Connect | OIDC é uma camada de identidade sobre OAuth 2.0. A demo não é SSO nem login federado. |
| SSO | Single Sign-On envolve identidade centralizada entre sistemas. Aqui tudo é local. |
| WebAuthn/FIDO2 | WebAuthn usa chaves assimétricas e autenticadores modernos. Aqui o tema é TOTP. |
| Biometria | Biometria pode desbloquear o app autenticador no celular, mas não aparece no protocolo TOTP da demo. |
| Certificados digitais | Certificados usam PKI e assinatura assimétrica. Esta demo usa segredo compartilhado TOTP e JWT HS256. |
| Senhas e banco | Para não desviar do tema, a conta é fixa e os dispositivos ficam em memória. |

> Resposta curta para apresentação: "A demo isola o conceito de posse do dispositivo. Ela não tenta resolver identidade completa, SSO nem autenticação corporativa. O objetivo é mostrar como um TOTP validado pode originar uma sessão representada por JWT."

## 3. Estrutura do projeto

O projeto é um Spring Boot com Java 21 e Maven.

| Área | Arquivos principais | Responsabilidade |
| --- | --- | --- |
| Entrada da aplicação | `TokenDeviceDemoApplication.java` | Sobe o Spring Boot e desliga a senha padrão gerada pelo Spring Security. |
| Configuração de segurança | `SecurityConfig.java` | Define rotas públicas, rotas protegidas, stateless e filtro JWT. |
| JWT | `JwtService.java`, `JwtAuthenticationFilter.java`, `JwtAuthentication.java` | Gera, valida e transforma JWT em autenticação no Spring Security. |
| TOTP | `TotpService.java`, `Base32Service.java`, `QrCodeService.java` | Gera segredo, monta URI `otpauth`, QR Code e valida códigos TOTP. |
| Dispositivos | `DeviceService.java`, `DeviceRepository.java`, `DeviceRecord.java`, `DeviceController.java` | Vincula, lista e revoga dispositivos em memória. |
| Autenticação | `AuthService.java`, `AuthController.java`, `VerifyTotpRequest.java`, `VerifyTotpResponse.java` | Valida TOTP e emite JWT. |
| Usuário fixo | `DemoUserService.java` | Aceita somente `otavio`. |
| Rotas auxiliares | `MeController.java`, `DemoStatusController.java`, `ApiExceptionHandler.java` | Mostra rota protegida, status didático e erros JSON. |
| Frontend | `index.html`, `styles.css`, `app.js` | Interface visual da apresentação. |
| Testes | `TokenDeviceDemoApplicationTests.java` | Prova os fluxos principais com MockMvc. |

## 4. Dependências principais

| Dependência | Uso na demo |
| --- | --- |
| `spring-boot-starter-web` | Cria os endpoints REST e serve o frontend estático. |
| `spring-boot-starter-security` | Protege rotas, configura filtros e `SecurityContextHolder`. |
| `spring-boot-starter-validation` | Valida requests com `@NotBlank` e `@Pattern`. |
| `jjwt-api`, `jjwt-impl`, `jjwt-jackson` | Cria e valida JWT assinado com HS256. |
| `zxing-core`, `zxing-javase` | Gera QR Code em PNG. |
| `commons-codec` | Codifica e decodifica Base32 para o segredo TOTP. |

> No código: as versões ficam no `pom.xml`: Java 21, Spring Boot 3.5.13, JJWT 0.13.0, ZXing 3.5.4 e Commons Codec 1.21.0.

## 5. Fluxo completo da autenticação

```text
1. POST /api/devices/enroll
   -> gera secretBase32
   -> cria otpauthUri
   -> cria QR Code
   -> salva DeviceRecord em memória

2. App autenticador escaneia o QR Code
   -> passa a ter o mesmo segredo do servidor
   -> calcula códigos TOTP a cada 30 segundos

3. POST /api/auth/verify-totp
   -> recebe username, deviceId e code
   -> valida usuário fixo
   -> valida dispositivo existente
   -> rejeita dispositivo revogado
   -> recalcula TOTP no backend
   -> impede reuso do mesmo time-step
   -> emite JWT se tudo estiver correto

4. GET /api/me
   -> frontend envia Authorization: Bearer <jwt>
   -> filtro valida assinatura e expiração
   -> Spring Security considera a requisição autenticada
```

O TOTP é usado no login. Depois disso, quem mantém a sessão é o JWT.

### Diagrama do fluxo no código

![Diagrama do fluxo no código](assets/diagrama-fluxo-codigo.png)

Legenda: o TOTP autentica o momento do login porque comprova posse do dispositivo. Depois que o backend valida esse código, o JWT passa a sustentar as rotas protegidas enquanto estiver assinado corretamente e dentro da expiração.

## 6. Endpoint de vinculação de dispositivo

Endpoint:

```http
POST /api/devices/enroll
```

Request:

```json
{
  "username": "otavio",
  "deviceName": "Celular do Otávio"
}
```

Response:

```json
{
  "username": "otavio",
  "deviceId": "...",
  "deviceName": "Celular do Otávio",
  "secretBase32": "...",
  "otpauthUri": "otpauth://totp/TokenDemo%3Aotavio?...",
  "qrCodeDataUri": "data:image/png;base64,...",
  "message": "Escaneie o QR Code no app autenticador"
}
```

### O que acontece no código

O método `DeviceService.enroll` faz quatro coisas importantes:

```java
String secret = base32Service.generateSecret();
String deviceId = UUID.randomUUID().toString();
DeviceRecord device = new DeviceRecord(deviceId, username, deviceName, secret, Instant.now());
deviceRepository.save(device);
```

1. Gera um segredo aleatório em Base32.
2. Cria um `deviceId` único.
3. Monta um `DeviceRecord` em memória.
4. Salva no `DeviceRepository`, que usa `ConcurrentHashMap`.

Depois o serviço monta a URI e o QR Code:

```java
String otpauthUri = qrCodeService.buildOtpAuthUri(username, secret);
String qrCodeDataUri = qrCodeService.toQrCodeDataUri(otpauthUri);
```

> Conceito-chave: o QR Code não é "mágico". Ele carrega uma URI `otpauth://` com o segredo. O app autenticador lê essa URI e passa a calcular os mesmos códigos que o servidor consegue recalcular.

## 7. O que é a URI otpauth

A URI gerada tem este formato:

```text
otpauth://totp/TokenDemo:otavio?secret=...&issuer=TokenDemo&algorithm=SHA1&digits=6&period=30
```

| Parte | Significado |
| --- | --- |
| `otpauth://totp` | Diz ao app autenticador que é uma conta TOTP. |
| `TokenDemo:otavio` | Label mostrado no app autenticador. |
| `secret` | Segredo compartilhado entre servidor e app. |
| `issuer` | Nome da aplicação emissora. |
| `algorithm=SHA1` | Algoritmo HMAC usado pelo TOTP. |
| `digits=6` | O código terá 6 dígitos. |
| `period=30` | O código muda a cada 30 segundos. |

## 8. Como o TOTP funciona

TOTP significa Time-based One-Time Password. Ele é baseado no HOTP, mas troca um contador manual por um contador derivado do tempo.

```text
timeStep = floor(currentUnixTimeSeconds / 30)
TOTP = HOTP(secret, timeStep)
```

No projeto:

```java
public long currentTimeStep() {
    return System.currentTimeMillis() / 1000 / TIME_STEP_SECONDS;
}
```

Como `TIME_STEP_SECONDS` vale `30`, o mesmo código dura apenas uma janela curta.

### Passo a passo do cálculo

O método `generateCode` em `TotpService` faz:

1. Decodifica o segredo Base32.
2. Converte o time-step para 8 bytes.
3. Calcula HMAC-SHA1 do contador usando o segredo.
4. Faz truncamento dinâmico.
5. Aplica módulo `1_000_000`.
6. Formata com 6 dígitos.

Trecho central:

```java
Mac mac = Mac.getInstance("HmacSHA1");
mac.init(new SecretKeySpec(key, "HmacSHA1"));
byte[] hash = mac.doFinal(counter);
```

O truncamento dinâmico escolhe parte do hash:

```java
int offset = hash[hash.length - 1] & 0x0F;
int binary = ((hash[offset] & 0x7F) << 24)
        | ((hash[offset + 1] & 0xFF) << 16)
        | ((hash[offset + 2] & 0xFF) << 8)
        | (hash[offset + 3] & 0xFF);
```

E o código final fica com 6 dígitos:

```java
int otp = binary % POWERS_OF_TEN[DIGITS];
return String.format("%0" + DIGITS + "d", otp);
```

> Resposta curta para apresentação: "O TOTP é um HOTP calculado sobre o tempo. O servidor e o celular têm o mesmo segredo; se os relógios estiverem próximos, os dois chegam ao mesmo código."

## 9. Por que existe tolerância de tempo

Na prática, o relógio do celular e o relógio do servidor podem estar alguns segundos diferentes. Por isso a demo aceita uma janela de tolerância:

```java
for (long step = currentStep - 1; step <= currentStep + 1; step++) {
    String expected = generateCode(secretBase32, step);
    if (constantTimeEquals(expected, code)) {
        return new VerificationResult(true, step);
    }
}
```

Isso significa:

| Janela | Aceita? | Motivo |
| --- | --- | --- |
| `currentStep - 1` | Sim | Celular ligeiramente atrasado. |
| `currentStep` | Sim | Relógios alinhados. |
| `currentStep + 1` | Sim | Celular ligeiramente adiantado. |
| Fora disso | Não | Código expirado ou inválido. |

Essa tolerância é didática e comum em sistemas TOTP. A demo mantém o limite em ±1 para não abrir uma janela grande demais.

## 10. Bloqueio de reuso do mesmo TOTP

Mesmo dentro dos 30 segundos, a demo rejeita usar o mesmo código duas vezes no mesmo dispositivo.

No `DeviceRecord`, existe:

```java
private Long lastUsedTimeStep;
```

No `AuthService`, depois de validar o TOTP:

```java
if (result.timeStep().equals(device.getLastUsedTimeStep())) {
    throw new IllegalArgumentException("Este codigo TOTP ja foi usado nesta janela de 30 segundos.");
}

device.markTimeStepUsed(result.timeStep());
```

Isso evita replay simples. Sem essa regra, alguém poderia capturar um código válido e tentar reutilizá-lo enquanto a janela de 30 segundos ainda estivesse aberta.

> Atenção: em produção, você também pensaria em rate limiting, auditoria, bloqueio por tentativas e persistência durável. Aqui o objetivo é mostrar o conceito de forma clara.

## 11. Endpoint de validação TOTP e emissão JWT

Endpoint:

```http
POST /api/auth/verify-totp
```

Request:

```json
{
  "username": "otavio",
  "deviceId": "...",
  "code": "123456",
  "trustDevice": true
}
```

Response de sucesso:

```json
{
  "accessToken": "...jwt...",
  "tokenType": "Bearer",
  "expiresInSeconds": 600,
  "message": "TOTP validado. JWT emitido com sucesso."
}
```

O `AuthService.verifyTotp` é o coração do login:

```java
demoUserService.requireDemoUser(request.username());

DeviceRecord device = deviceService.requireDevice(request.deviceId());
if (!device.getUsername().equals(request.username())) {
    throw new IllegalArgumentException("Dispositivo nao pertence ao usuario informado.");
}
if (device.isRevoked()) {
    throw new IllegalArgumentException("Dispositivo revogado...");
}
```

Depois ele valida o TOTP:

```java
TotpService.VerificationResult result = totpService.verify(device.getSecretBase32(), request.code());
if (!result.valid()) {
    throw new IllegalArgumentException("Codigo invalido, expirado, reutilizado ou dispositivo revogado.");
}
```

Por fim, emite o JWT:

```java
String jwt = jwtService.generateToken(request.username(), request.deviceId());
```

## 12. O que é JWT nesta demo

JWT significa JSON Web Token. Ele é um token compacto com três partes:

```text
header.payload.signature
```

| Parte | O que contém |
| --- | --- |
| Header | Tipo do token e algoritmo de assinatura. |
| Payload | Claims: usuário, dispositivo, emissor, emissão, expiração. |
| Signature | Assinatura que impede alteração sem a chave correta. |

No projeto, o JWT é assinado com HS256. Isso significa HMAC usando SHA-256 e uma chave compartilhada do servidor.

Claims usadas:

| Claim | Exemplo | Significado |
| --- | --- | --- |
| `sub` | `otavio` | Subject: usuário autenticado. |
| `device_id` | UUID | Dispositivo usado no login TOTP. |
| `amr` | `["totp"]` | Authentication Methods References: método usado. |
| `iat` | timestamp | Quando o token foi emitido. |
| `exp` | timestamp | Quando o token expira. |
| `iss` | `TokenDemo` | Emissor do token. |

> Resposta curta para apresentação: "Depois que o servidor valida o TOTP, ele emite um JWT curto. O JWT vira a credencial temporária para acessar as rotas protegidas sem reenviar o TOTP a cada requisição."

## 13. Como o JwtService gera o token

No `JwtService.generateToken`:

```java
Instant now = Instant.now();
Instant expiresAt = now.plusSeconds(expirationSeconds);
```

Como `expirationSeconds` vem de `application.yml` com valor `600`, o token dura 10 minutos.

O builder do JJWT monta o token:

```java
return Jwts.builder()
        .issuer(issuer)
        .subject(username)
        .claim("device_id", deviceId)
        .claim("amr", List.of("totp"))
        .issuedAt(Date.from(now))
        .expiration(Date.from(expiresAt))
        .signWith(key, Jwts.SIG.HS256)
        .compact();
```

A chave vem do `application.yml`:

```yaml
token-demo:
  issuer: TokenDemo
  jwt-expiration-seconds: 600
  jwt-secret-base64: ...
```

O código tem um comentário importante: chave fixa é aceitável apenas para demonstração. Em produção, a chave deve vir de variável de ambiente, cofre de segredo ou infraestrutura equivalente.

## 14. Como o JWT é validado

O `JwtService` também valida assinatura, expiração e issuer:

```java
return Jwts.parser()
        .verifyWith(key)
        .requireIssuer(issuer)
        .build()
        .parseSignedClaims(token)
        .getPayload();
```

Se o token for alterado, expirado ou tiver issuer diferente, a biblioteca lança exceção. O filtro captura essa falha e responde `401`.

## 15. Filtro JWT e Spring Security

O filtro `JwtAuthenticationFilter` roda antes do filtro padrão de username/senha:

```java
.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
```

Ele procura o header:

```http
Authorization: Bearer <jwt>
```

No código:

```java
String authorization = request.getHeader("Authorization");
```

Se o header começar com `Bearer `, o filtro extrai o token:

```java
String token = authorization.substring(7);
```

Depois cria uma autenticação simples:

```java
JwtAuthentication jwt = new JwtAuthentication(
        jwtService.getUsername(token),
        jwtService.getDeviceId(token),
        jwtService.getIssuedAt(token),
        jwtService.getExpiration(token)
);
UsernamePasswordAuthenticationToken authentication =
        new UsernamePasswordAuthenticationToken(jwt, null, List.of());
SecurityContextHolder.getContext().setAuthentication(authentication);
```

Esse é o momento em que a requisição passa a ser considerada autenticada pelo Spring Security.

## 16. SecurityConfig explicado

O projeto desabilita CSRF:

```java
.csrf(AbstractHttpConfigurer::disable)
```

Isso faz sentido na demo porque a API é stateless e usa Bearer token, não sessão de navegador.

Também define:

```java
.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
```

Stateless significa: o servidor não guarda sessão HTTP tradicional. Cada requisição protegida precisa trazer o JWT.

Rotas públicas:

```text
/
/index.html
/styles.css
/app.js
/api/devices/enroll
/api/auth/verify-totp
/api/demo/status
```

Todas as outras rotas exigem autenticação:

```java
.anyRequest().authenticated()
```

## 17. Rota protegida /api/me

Endpoint:

```http
GET /api/me
Authorization: Bearer <jwt>
```

Response:

```json
{
  "username": "otavio",
  "authenticatedBy": "totp",
  "deviceId": "...",
  "jwtIssuedAt": "...",
  "jwtExpiresAt": "...",
  "message": "Voce acessou uma rota protegida usando JWT."
}
```

Essa rota prova que o backend reconheceu o JWT e colocou a autenticação no contexto do Spring Security.

No controller:

```java
JwtAuthentication jwt = (JwtAuthentication) authentication.getPrincipal();
```

O `principal` veio do filtro JWT, não de senha.

## 18. Listagem e revogação de dispositivos

Endpoint protegido:

```http
GET /api/devices
```

Ele retorna os dispositivos salvos em memória:

```json
[
  {
    "deviceId": "...",
    "username": "otavio",
    "deviceName": "Celular do Otávio",
    "createdAt": "...",
    "revoked": false,
    "lastUsedTimeStep": 123456
  }
]
```

Endpoint protegido:

```http
POST /api/devices/{deviceId}/revoke
```

No código:

```java
DeviceRecord device = requireDevice(deviceId);
device.revoke();
```

Depois disso, o `AuthService` rejeita novas tentativas TOTP:

```java
if (device.isRevoked()) {
    throw new IllegalArgumentException("Dispositivo revogado...");
}
```

> Conceito-chave: revogar dispositivo é importante quando o celular foi perdido, trocado ou deixou de ser confiável. A revogação bloqueia novos logins com aquele segredo.

## 19. O frontend em app.js

O frontend é propositalmente simples: HTML, CSS e JavaScript puro.

Ele guarda o JWT em memória:

```javascript
let accessToken = null;
```

Não usa `localStorage`. Isso é uma escolha didática de segurança: se a página for recarregada, o token some.

### Vincular dispositivo

O botão "Gerar QR Code" chama:

```javascript
requestJson("/api/devices/enroll", {
    method: "POST",
    body: {
        username: elements.enrollUsername.value.trim(),
        deviceName: elements.deviceName.value.trim()
    }
});
```

Depois preenche QR Code, segredo e `deviceId`.

### Validar TOTP

O botão "Validar TOTP e gerar JWT" chama:

```javascript
requestJson("/api/auth/verify-totp", {
    method: "POST",
    body: {
        username: elements.enrollUsername.value.trim(),
        deviceId: elements.verifyDeviceId.value.trim(),
        code: elements.totpCode.value.trim(),
        trustDevice: elements.trustDevice.checked
    }
});
```

Se der certo:

```javascript
accessToken = data.accessToken;
renderJwt(accessToken);
```

### Decodificar JWT no navegador

O frontend separa o token:

```javascript
const parts = token.split(".");
```

Depois decodifica header e payload:

```javascript
const header = decodeJwtPart(parts[0]);
const payload = decodeJwtPart(parts[1]);
```

A assinatura é exibida como texto, mas não é validada no navegador. Quem valida assinatura de verdade é o backend.

> Atenção: decodificar JWT não é validar JWT. Qualquer pessoa consegue decodificar header e payload. A segurança está na assinatura validada pelo servidor.

## 20. Tratamento de erros

O `ApiExceptionHandler` evita expor stack trace no frontend.

Erros de regra de negócio viram `400`:

```java
@ExceptionHandler(IllegalArgumentException.class)
public ResponseEntity<ApiError> badRequest(...)
```

Falhas de JWT viram `401` no filtro ou no `authenticationEntryPoint`.

Isso permite explicar claramente:

| Situação | Status |
| --- | --- |
| Código TOTP errado | 400 |
| Código TOTP reutilizado | 400 |
| Dispositivo revogado | 400 |
| JWT ausente | 401 |
| JWT inválido | 401 |
| JWT expirado | 401 |

## 21. O que os testes provam

O arquivo `TokenDeviceDemoApplicationTests.java` usa `MockMvc` para testar os fluxos sem abrir navegador.

| Teste | O que garante |
| --- | --- |
| `enrollmentReturnsSecretOtpAuthUriAndQrCode` | Enrollment devolve segredo, URI `otpauth` e QR Code. |
| `validTotpGeneratesJwtAndCanAccessMe` | TOTP correto gera JWT e acessa `/api/me`. |
| `wrongTotpIsRejected` | Código errado retorna erro. |
| `reusedTotpTimeStepIsRejected` | Mesmo código na mesma janela é bloqueado. |
| `revokedDeviceCannotAuthenticateAgain` | Dispositivo revogado não autentica de novo. |
| `protectedDeviceRoutesRequireJwt` | Listagem exige JWT. |
| `invalidOrExpiredJwtReceivesUnauthorized` | JWT ausente, inválido ou expirado retorna 401. |

> No código: existe um método de teste `generateCurrentCodeForTests` no `TotpService`. Ele ajuda os testes a gerar o TOTP atual sem depender de um celular real.

## 22. Roteiro de apresentação em 7 minutos

### Minuto 0 a 1: contexto

Explique que a demo mostra posse de dispositivo autenticador. Não é OAuth, não é SSO, não é senha.

Frase pronta:

```text
"O objetivo é mostrar como um servidor vincula um autenticador TOTP, valida o código temporário e emite um JWT para representar a sessão autenticada."
```

### Minuto 1 a 2: QR Code e segredo

Clique em "Gerar QR Code". Mostre `secretBase32`, `deviceId` e QR Code.

Explique:

```text
"O QR Code carrega a URI otpauth. Dentro dela está o segredo compartilhado. O app autenticador e o servidor passam a conhecer o mesmo segredo."
```

### Minuto 2 a 3: TOTP

Abra o app autenticador e mostre o código de 6 dígitos mudando.

Explique:

```text
"O código muda porque ele é calculado com base no tempo. A cada 30 segundos, o time-step muda e o resultado também muda."
```

### Minuto 3 a 4: JWT

Digite o código, valide e mostre o JWT decodificado.

Explique:

```text
"O TOTP foi usado para autenticar. Agora o backend emite um JWT curto, assinado e com expiração de 10 minutos."
```

### Minuto 4 a 5: rota protegida

Clique em acessar `/api/me`.

Explique:

```text
"Nesta chamada o TOTP não é enviado. A prova de sessão é o header Authorization: Bearer com o JWT."
```

### Minuto 5 a 6: revogação

Liste dispositivos e revogue.

Explique:

```text
"Revogar o dispositivo impede novos logins TOTP com aquele segredo. Isso é essencial quando o autenticador deixa de ser confiável."
```

### Minuto 6 a 7: fechamento

Tente validar de novo com o dispositivo revogado e mostre a falha.

Feche com:

```text
"A demo separa bem as responsabilidades: TOTP comprova posse do dispositivo no login; JWT representa a sessão por tempo limitado; revogação bloqueia novos logins daquele autenticador."
```

## 23. Perguntas e respostas para defesa

### Por que usar TOTP?

Porque TOTP demonstra posse de um segredo que está no app autenticador e no servidor. O código muda com o tempo e não depende de senha nesta demo.

### O QR Code é o código TOTP?

Não. O QR Code carrega o segredo e os parâmetros da conta. O código TOTP é calculado depois pelo app autenticador.

### O servidor salva o código TOTP?

Não. O servidor salva o segredo. Quando recebe um código, ele recalcula o TOTP esperado para a janela atual e compara.

### Por que aceitar ±1 janela?

Para tolerar pequenas diferenças de relógio entre celular e servidor. Sem isso, códigos corretos poderiam falhar por poucos segundos.

### Por que bloquear reuso do mesmo time-step?

Para reduzir replay. Mesmo que o código ainda esteja dentro dos 30 segundos, ele não deve gerar mais de uma autenticação válida no mesmo dispositivo.

### JWT é criptografado?

Não nesta demo. Ele é assinado. Header e payload podem ser decodificados por qualquer pessoa, mas não podem ser alterados sem quebrar a assinatura.

### O que garante que o JWT é válido?

A assinatura HS256, o issuer esperado e a expiração. O backend valida tudo isso antes de liberar a rota protegida.

### Por que não usar localStorage?

Porque `localStorage` persiste o token mesmo após recarregar a página e aumenta exposição em caso de XSS. Para a demo, guardar em memória é mais simples e seguro.

### Revogar dispositivo invalida JWT já emitido?

Nesta demo, não. A revogação bloqueia novos logins TOTP. JWTs já emitidos expiram sozinhos em até 10 minutos. Em produção, poderia existir blacklist, sessão persistida ou rotação de chave.

### Por que usar armazenamento em memória?

Para manter a demo curta e focada. Em produção, dispositivos, eventos e revogações deveriam estar em banco de dados.

## 24. Glossário essencial

| Termo | Definição |
| --- | --- |
| TOTP | Senha de uso único baseada em tempo. |
| HOTP | Senha de uso único baseada em contador. TOTP usa HOTP com contador derivado do tempo. |
| Base32 | Codificação textual usada para representar o segredo TOTP. |
| QR Code | Imagem que carrega a URI `otpauth` para facilitar cadastro no app autenticador. |
| otpauth URI | Formato entendido por apps autenticadores para cadastrar contas TOTP. |
| JWT | Token compacto com header, payload e assinatura. |
| Claim | Campo dentro do payload do JWT. |
| `sub` | Claim que indica o usuário principal. |
| `iss` | Claim que indica o emissor do token. |
| `iat` | Claim que indica quando o token foi emitido. |
| `exp` | Claim que indica quando o token expira. |
| Bearer | Tipo de uso em que quem possui o token consegue apresentá-lo como credencial. |
| Stateless | Modelo em que cada requisição traz sua própria prova de autenticação. |
| Revogação | Ato de tornar um dispositivo inválido para novos logins. |

## 25. Checklist para estudar o código

Use esta lista antes da apresentação:

- Sei explicar por que existe o usuário fixo `otavio`.
- Sei explicar o que é o `secretBase32`.
- Sei explicar por que o QR Code é uma URI `otpauth`.
- Sei explicar o cálculo `floor(currentUnixTimeSeconds / 30)`.
- Sei explicar HMAC-SHA1 sem entrar em matemática pesada.
- Sei explicar por que o código tem 6 dígitos.
- Sei explicar a tolerância de ±1 janela.
- Sei explicar o bloqueio de reuso do time-step.
- Sei explicar os claims do JWT.
- Sei explicar assinatura vs criptografia.
- Sei explicar o filtro JWT.
- Sei explicar por que `/api/me` não recebe TOTP.
- Sei explicar o efeito da revogação.
- Sei explicar o que mudaria em produção.

## 26. Mapa mental final

```text
Dispositivo autenticador
        |
        | escaneia QR Code com segredo
        v
Gera TOTP de 6 dígitos
        |
        | POST /api/auth/verify-totp
        v
Backend valida segredo + tempo + revogação + reuso
        |
        | se válido
        v
JWT assinado por 10 minutos
        |
        | Authorization: Bearer <jwt>
        v
Rotas protegidas no Spring Security
```

## 27. Versão de bolso

Se você precisar explicar em 30 segundos:

```text
"A aplicação cadastra um dispositivo autenticador gerando um segredo Base32 e um QR Code no formato otpauth. O app autenticador usa esse segredo para gerar códigos TOTP de 6 dígitos a cada 30 segundos. O backend recalcula o código esperado com HMAC-SHA1 e aceita uma pequena tolerância de relógio. Se o TOTP estiver correto, não reutilizado e o dispositivo não estiver revogado, o backend emite um JWT HS256 de 10 minutos. A partir daí, as rotas protegidas usam Authorization: Bearer <jwt>, e não o TOTP. A revogação impede novos logins daquele dispositivo."
```

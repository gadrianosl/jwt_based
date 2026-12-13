# JWT Based — autenticação para a série de vídeos

API didática em Java 26 e Spring Boot 4.1.0. Continuação do projeto `session_based`.
Esta branch acrescenta uma interface de login em HTML, CSS e JavaScript puro, servida pelo próprio Spring Boot. Não utiliza Angular, Thymeleaf ou dependências frontend.

## Executar

Pré-requisitos: JDK 26. O Maven Wrapper baixa Maven 3.9.16.

```bash
./mvnw verify
./mvnw spring-boot:run
```

A aplicação escuta somente na interface local, porta 8081. Depois de iniciar, abra:

```text
http://localhost:8081
```

Contas **públicas de laboratório**, armazenadas em memória com BCrypt:
- `aluno` / `aluno123` — autoridade `read`
- `admin` / `admin123` — autoridades `read` e `admin`

Não há banco externo, variáveis secretas ou cadastro neste primeiro projeto. O foco é emissão e validação de tokens.

## Usar a tela

1. Abra `http://localhost:8081`.
2. Informe usuário e senha ou use um dos botões de demonstração.
3. Após o login, a tela recebe o `access_token`.
4. Clique em **Consultar meu perfil** para chamar `GET /api/me`.
5. Clique em **Testar área admin** para chamar `GET /api/admin`.
6. Use **Sair** para apagar o token da memória da página.

O token é mantido somente em uma variável JavaScript em memória; não é gravado em `localStorage`, `sessionStorage` ou cookie. Atualizar a página encerra a sessão visual e exige novo login. Isso é uma escolha didática, não uma estratégia completa de gerenciamento de sessão para produção.

## Experimentar pelo terminal

A interface não substitui os testes por cURL. Para testar diretamente:

```bash
# Sem token: 401
curl -i http://localhost:8081/api/me

# Login e armazenamento do token no terminal
TOKEN=$(curl -fsS http://localhost:8081/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"aluno","password":"aluno123"}' \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["access_token"])')

# 200: identidade do aluno
curl -i http://localhost:8081/api/me -H "Authorization: Bearer $TOKEN"

# 403: autenticado, mas sem a permissão admin
curl -i http://localhost:8081/api/admin -H "Authorization: Bearer $TOKEN"
unset TOKEN
```

Refaça o login com a conta `admin` para obter 200 em `/api/admin`.
Senhas erradas recebem 401; campos vazios recebem 400.

## Estrutura para acompanhar a aula

- `SecurityConfig`: regras HTTP, usuários fictícios, BCrypt, AuthenticationManager, RSA e validação do JWT.
- `AuthController`: recebe credenciais em JSON e solicita autenticação.
- `TokenService`: emite JWT RS256 com `sub`, `iss`, `aud`, `iat`, `exp` e `scope`.
- `ApiController`: identidade autenticada e rota com autorização administrativa.
- `src/main/resources/static/index.html`: tela de login, armazenamento temporário do JWT em memória e chamadas aos endpoints protegidos.
- `AuthenticationErrors`: resposta genérica para falhas de credenciais.
- `AuthenticationTests`: testes de integração com requisições HTTP reais.
- [Roteiro do vídeo 5](docs/roteiro-video5-jwt.md): explicação, ordem dos arquivos e demonstrações.

## Decisões e limites do laboratório

- Access token válido por cinco minutos. A validação padrão do Spring aceita tolerância de relógio de até 60 segundos; não espere recusa no segundo exato da expiração.
- Um novo par RSA é gerado a cada inicialização. Tokens anteriores deixam de funcionar após reiniciar. Instâncias independentes não compartilham essas chaves. Isso é uma simplificação didática, não uma implementação de rotação de chaves para produção.
- Não há refresh token, endpoint de logout ou lista de revogação. O botão Sair limpa o token da página, mas não revoga cópias existentes.
- `STATELESS` impede usar sessão HTTP para manter autenticação. A aplicação ainda possui estado: usuários e chaves em memória.
- CSRF desabilitado porque a autenticação da API utiliza o cabeçalho Bearer e não cookie de autenticação. A tela e a API são servidas na mesma origem, portanto não é necessário liberar CORS para este frontend.
- O JWT é assinado, não criptografado. Não inclua senha ou informações sigilosas nas claims.
- Em produção: HTTPS, gestão persistente e segura de chaves, rotação, identidade/usuários persistidos, limitação de tentativas e estratégia de renovação/revogação. Considere um provedor OAuth 2.0/OIDC; este login próprio não implementa um Authorization Server completo.

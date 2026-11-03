# JWT Based — autenticação para a série de vídeos

API didática em Java 26 e Spring Boot 4.1.0. Continuação do projeto `session_based`.
Aqui não há telas Thymeleaf: usamos JSON e `Authorization: Bearer` para observar o protocolo.

## Executar

Pré-requisitos: JDK 26, curl e Python 3 para os exemplos de terminal. O Maven Wrapper baixa Maven 3.9.16.

```bash
./mvnw verify
./mvnw spring-boot:run
```

A API escuta somente na interface local, porta 8081, permitindo executar o projeto anterior na porta 8080.
No ambiente de nuvem preparado nesta conversa:

```bash
source /workspace/setup/java-env.sh
./mvnw -s /workspace/setup/maven-settings.xml -Dmaven.repo.local=/workspace/.m2/repository verify
./mvnw -s /workspace/setup/maven-settings.xml -Dmaven.repo.local=/workspace/.m2/repository spring-boot:run
```

Contas **públicas de laboratório**, armazenadas em memória com BCrypt: `aluno` / `aluno123` e `admin` / `admin123`.
Não há banco externo, variáveis secretas ou cadastro neste primeiro projeto. O foco é emissão e validação de tokens.

## Experimentar

```bash
# Sem token: 401
curl -i http://localhost:8081/api/me

# Login: 200, access_token, token_type e expires_in
curl -i http://localhost:8081/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"username":"aluno","password":"aluno123"}'

# Guarda o token fictício somente na memória deste terminal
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
- `AuthenticationErrors`: resposta genérica para falhas de credenciais.
- `AuthenticationTests`: oito testes de integração com requisições HTTP reais.
- [Roteiro do vídeo 5](docs/roteiro-video5-jwt.md): explicação, ordem dos arquivos e demonstrações.

## Decisões e limites do laboratório

- Access token válido por cinco minutos. A validação padrão do Spring aceita tolerância de relógio de até 60 segundos; não espere recusa no segundo exato da expiração.
- Um novo par RSA é gerado a cada inicialização. Tokens anteriores deixam de funcionar após reiniciar. Instâncias independentes não compartilham essas chaves. Isso é uma simplificação didática, não uma implementação de rotação de chaves para produção.
- Não há refresh token, endpoint de logout ou lista de revogação. Apagar um token do cliente não revoga cópias. Evoluções previstas no roteiro.
- `STATELESS` impede usar sessão HTTP para manter autenticação. A aplicação ainda possui estado: usuários e chaves em memória.
- CSRF desabilitado porque esta API aceita autenticação apenas pelo cabeçalho Bearer, sem cookie de autenticação. Se adicionar autenticação por cookie, reavalie a proteção. CORS não foi liberado; os exemplos usam terminal/Postman.
- O JWT é assinado, não criptografado. Não inclua senha ou informações sigilosas nas claims. O emissor vem da configuração, não é um endpoint que precisa ser consultado para validar cada token.
- Em produção: HTTPS, gestão persistente e segura de chaves, rotação, identidade/usuários persistidos, limitação de tentativas e estratégia de renovação/revogação. Considere um provedor OAuth 2.0/OIDC; este login próprio não implementa um Authorization Server completo.

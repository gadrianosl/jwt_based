# Vídeo 5 — Da pulseira de sessão ao ingresso JWT

Duração sugerida: 30 a 40 minutos. Objetivo: autenticar por JSON, emitir um JWT e usá-lo em uma API sem sessão de autenticação no servidor.

## 1. Preparação e resultado esperado — 2 minutos

Execute os comandos do README e deixe o terminal e o editor lado a lado. Use somente as contas fictícias deste projeto. O projeto anterior pode continuar na porta 8080; este usa 8081.

Antes da gravação, execute `./mvnw verify`. Prepare duas abas do terminal: uma para o servidor, outra para curl. Não use tokens de serviços reais nem cole tokens em decodificadores online.

Fala sugerida:

> Até aqui construímos uma aplicação com páginas e autenticação por sessão. Agora vamos criar uma API. O cliente envia usuário e senha no login, recebe um token e apresenta esse token nas próximas requisições. Vamos entender cada etapa, inclusive o que acontece quando o token é alterado ou quando o usuário não tem permissão.

Mostre a estrutura do projeto. Não há HTML nem banco nesta etapa. Os usuários em memória permitem concentrar a aula no fluxo JWT; o armazenamento de usuários pode ser trocado depois sem mudar o formato do protocolo.

## 2. A analogia do parque — 4 minutos

> Na aplicação anterior, você recebia uma pulseira com um número. O parque mantinha um registro interno para saber quem estava associado àquele número e se a entrada continuava válida. O número era o identificador de sessão; o registro ficava no servidor.
>
> Agora imagine um ingresso que traz informações: visitante aluno, acesso aos brinquedos comuns, válido até determinado horário e emitido pelo Parque A. Esse ingresso recebe uma assinatura digital.
>
> Cada brinquedo tem como verificar a assinatura e as regras do ingresso. Ele não precisa consultar um cadastro de sessões para descobrir o significado de um número. Essa é a ideia da validação local de um JWT.
>
> A assinatura não esconde o texto do ingresso. Ela permite detectar uma alteração. Se alguém trocar “brinquedos comuns” por “VIP”, a assinatura deixará de corresponder ao conteúdo. Mas uma cópia exata de um ingresso válido ainda pode ser apresentada por outra pessoa.

Faça o vínculo:

| Parque | API |
| --- | --- |
| Bilheteria confere a identidade | AuthenticationManager valida usuário e senha |
| Ingresso com dados e assinatura | JWT assinado com RS256 |
| Identificação do visitante | `sub` |
| Parque emissor | `iss` |
| Parque/API que deve aceitar o ingresso | `aud` |
| Horário limite | `exp` |
| Tipos de brinquedo permitidos | `scope` |
| Funcionário verifica o ingresso | Filtros do Resource Server e JwtDecoder |

> JWT é um formato de token. Bearer significa que quem apresenta uma credencial válida pode usá-la: não é necessário reapresentar a senha em cada acesso. Por isso, precisamos proteger o token.

## 3. Dependências e configuração — 3 minutos

Abra `pom.xml` e explique:

1. Web: recebe e devolve JSON por HTTP.
2. Security: autenticação, autorização e BCrypt.
3. OAuth2 Resource Server: suporte do Spring para receber e validar Bearer JWT; não vamos escrever um filtro de JWT do zero.
4. Validation: rejeita requisições de login vazias ou com campos excessivos.
5. Security Test: infraestrutura para validar o comportamento.

Abra `application.properties`: porta 8081, emissor, público esperado e duração de cinco minutos. O `issuer` é um identificador comparado na validação; nossa configuração não consulta essa URL a cada requisição. As URLs HTTP deste exemplo são locais; use HTTPS fora do laboratório.

## 4. Quem confere a senha? — 4 minutos

Abra `SecurityConfig`, começando pelos beans `passwordEncoder`, `users` e `authenticationManager`.

> Continuamos usando BCrypt. JWT não substitui o hash da senha. São duas etapas diferentes: primeiro confirmamos as credenciais; depois emitimos uma credencial temporária para as próximas requisições.

Mostre os usuários `aluno` e `admin`. As autoridades são `read` e `admin`, definidas pelo servidor. O corpo do login não permite ao cliente escolher permissões.

Explique `DaoAuthenticationProvider`: ele carrega o usuário pelo UserDetailsService e usa o PasswordEncoder para comparar a senha enviada com o hash. A aplicação não decodifica BCrypt.

## 5. Receber login e emitir o token — 5 minutos

Abra `AuthController`:

1. `POST /auth/login` recebe `username` e `password` em JSON.
2. `@Valid` aplica as regras de preenchimento.
3. `unauthenticated` representa as credenciais que ainda precisam ser verificadas.
4. `authenticate` retorna a identidade autenticada ou lança uma exceção.
5. Somente após sucesso chamamos `TokenService.issue`.
6. `Cache-Control: no-store` orienta caches a não armazenarem a resposta com token.

Abra `AuthenticationErrors`: a falha retorna 401 e mensagem genérica, sem revelar se o usuário existe.

Abra `TokenService`. Mostre `sub`, `iss`, `aud`, `iat`, `exp` e `scope`. Explique que as permissões vêm do resultado da autenticação. O retorno contém `access_token`, `token_type: Bearer` e `expires_in` em segundos.

> O JWT assinado que estamos usando tem três partes separadas por pontos: cabeçalho, conteúdo e assinatura. As duas primeiras usam Base64URL, que é uma codificação, não uma criptografia.

Em `SecurityConfig`, mostre o par RSA. A chave privada assina; a pública verifica. O emissor precisa proteger a chave privada. Uma API que só verifica tokens não precisa receber a chave privada.

> Neste laboratório geramos as chaves ao iniciar. Em produção, elas precisam de armazenamento seguro e de uma política de rotação. Reiniciar e trocar tudo, como fazemos aqui, não é essa política.

## 6. O caminho de uma requisição protegida — 4 minutos

Volte ao método `securityFilterChain`:

1. Somente o POST de login é público.
2. `/api/admin` exige `SCOPE_admin`.
3. As outras rotas exigem autenticação.
4. `STATELESS`: não recuperamos nem salvamos a autenticação em sessão HTTP.
5. `oauth2ResourceServer(...jwt...)`: ativa o processamento de Bearer JWT pelo Spring.
6. CSRF está desabilitado para este contrato de API: autenticação exclusivamente pelo cabeçalho, sem cookie de autenticação. Isso não deve ser copiado automaticamente para aplicações que autenticam com cookies.

Abra `jwtDecoder`: assinatura RSA, emissor, datas e público esperado são verificados. O algoritmo aceito aqui é RS256. Ler o conteúdo do token não basta para confiar nele.

> Ao receber o token, a API primeiro verifica se ele é aceitável. Depois avalia se o usuário pode acessar aquela rota. Token válido não significa permissão para tudo.

Explique que o Spring converte os valores da claim `scope` em autoridades com prefixo `SCOPE_`. Assim, `admin` no token corresponde a `SCOPE_admin` na regra.

Abra `ApiController`: `@AuthenticationPrincipal Jwt` recebe o token já validado. O controller não precisa repetir a verificação da assinatura.

## 7. Demonstração no terminal — 6 a 8 minutos

Use os comandos completos do README, nesta ordem:

| Ação | Resultado esperado | Explicação |
| --- | --- | --- |
| GET `/api/me` sem token | 401 | Falta autenticação |
| Login com senha errada | 401 | As credenciais não foram aceitas |
| Login com campos vazios | 400 | Corpo não atende à validação |
| Login de aluno correto | 200 e token | Credencial temporária emitida |
| GET `/api/me` com esse token | 200 | Identidade obtida do JWT validado |
| GET `/api/admin` com token de aluno | 403 | Identidade válida, permissão insuficiente |
| Login de admin e GET `/api/admin` | 200 | Token contém o escopo necessário |
| GET `/api/me` com `Bearer invalido` | 401 | Não há JWT aceitável |

Mostre a resposta sem `Set-Cookie: JSESSIONID`. O cliente envia o cabeçalho Bearer explicitamente. Não há formulário de login nem redirecionamento para uma página HTML.

Para visualizar o payload de um token fictício, localmente:

```bash
# TOKEN deve ter sido definido como no README
printf '%s' "$TOKEN" | python3 -c '
import sys,json,base64
part=sys.stdin.read().split(".")[1]
print(json.dumps(json.loads(base64.urlsafe_b64decode(part+"="*(-len(part)%4))),indent=2))'
```

> Esse comando só lê. Ele não verifica a assinatura. Conseguir enxergar “admin” em um payload não prova que o token foi emitido por nós.

Mostre o teste `modifiedPayloadIsRejected`: ele modifica o conteúdo e mantém a assinatura anterior. A API responde 401. Compare com `wrongIssuerIsRejected` e `wrongAudienceIsRejected`: mesmo com uma assinatura produzida pela chave da aplicação, claims incompatíveis causam recusa.

## 8. Expiração e o significado de logout — 4 minutos

Mostre `expiredTokenIsRejected`: o token está suficientemente vencido para superar a tolerância de relógio e recebe 401.

Se quiser demonstrar a espera na gravação, reinicie com duração curta:

```bash
./mvnw spring-boot:run -Dspring-boot.run.arguments=--app.jwt.ttl=PT10S
```

Emita um novo token após o reinício. Mostre acesso imediato e repita após mais de 70 segundos; a validação padrão tem até 60 segundos de tolerância de relógio. Não confunda a troca de chaves no reinício com a expiração: use o token novo durante a mesma execução.

> Na sessão, cancelávamos o registro da pulseira no servidor. Aqui, apagar o ingresso do nosso bolso não cancela uma cópia guardada por outra pessoa. Enquanto o token satisfizer as regras de validação, a cópia ainda pode ser aceita.

Demonstração opcional com token fictício:

```bash
COPIA="$TOKEN"
unset TOKEN
curl -i http://localhost:8081/api/me -H "Authorization: Bearer $COPIA"
unset COPIA
```

O resultado é 200 se o token ainda for aceito. Apagar uma variável não revoga credenciais. Este projeto não oferece um endpoint de logout que finja fazer essa revogação.

> Uma duração curta limita a janela de uso de um token roubado. Para bloquear antes da expiração, precisamos acrescentar uma estratégia, como consultar uma lista de tokens revogados. Essa consulta introduz estado e muda o custo da validação.

## 9. Fechamento e sequência dos vídeos — 2 minutos

> A pulseira da sessão apontava para um registro. O JWT carrega informações assinadas que a API verifica. As duas abordagens precisam proteger a credencial do cliente. JWT não é automaticamente mais seguro e não elimina banco de dados, estado ou decisões de arquitetura.

Próximos episódios sugeridos:

- **Vídeo 6 — Usuários persistidos:** substituir usuários em memória por JPA, manter BCrypt e definir permissões pelo servidor. Validar username único e restringir cadastro administrativo.
- **Vídeo 7 — Access token e refresh token:** access token curto; refresh token separado, persistido com proteção, rotação e detecção de reutilização. Na analogia, o refresh é o comprovante usado na bilheteria para pedir um novo ingresso, não o ingresso apresentado nos brinquedos.
- **Vídeo 8 — Logout e revogação:** revogar refresh impede novas emissões; não cancela automaticamente access tokens existentes. Comparar esperar a expiração com consultar uma denylist.
- **Vídeo 9 — Cliente web e implantação:** armazenamento/transporte, XSS e CSRF, HTTPS, CORS restrito, gestão de chaves e avaliação de um provedor OAuth 2.0/OIDC.

Gancho:

> Agora nossa API sabe emitir e conferir um ingresso. No próximo passo vamos ligar essa autenticação aos usuários do banco. Depois vamos resolver outra pergunta: como renovar o acesso sem pedir a senha toda hora e como encerrar esse acesso de verdade?

## Checklist antes de gravar

- `verify` executa oito testes e termina com sucesso.
- Login válido retorna token; senha errada dá 401; corpo inválido dá 400.
- Aluno recebe 200 em `/api/me` e 403 em `/api/admin`; admin recebe 200 nos dois.
- Token alterado, expirado, com emissor errado e público errado recebe 401.
- Não há JSESSIONID para manter autenticação.
- Explicar que as chaves são temporárias e os usuários fictícios estão em memória.
- Não apresentar refresh, revogação ou cadastro como recursos já implementados.

## Referências

- Spring Security — JWT Resource Server: https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html
- Spring Security — Password Storage: https://docs.spring.io/spring-security/reference/features/authentication/password-storage.html
- JWT: https://www.rfc-editor.org/rfc/rfc7519
- JWT Best Current Practices: https://www.rfc-editor.org/rfc/rfc8725
- Bearer Token Usage: https://www.rfc-editor.org/rfc/rfc6750

# Deploy do backend Chronos

## O que o repositório contém

- Java 21, Maven Wrapper e Spring Boot 4.0.3 (`tech/pom.xml`).
- MySQL `chronos_db`, com Hibernate em `validate`; o volume novo é inicializado pelo script existente `database/chronos_db.sql`.
- Redis usado como cache (`spring.cache.type=redis`, TTL 30 minutos); host, porta e senha são configuráveis.
- RabbitMQ usado pelo publisher de e-mail, com exchange `email.exchange` e routing key `email.send`. O código não declara uma fila nem a binding `email.send.queue`; isso precisa ser confirmado/configurado junto ao repositório do microserviço.
- S3 via AWS SDK for Java v2. A cadeia padrão de credenciais do SDK agora permite usar a Instance Profile; nenhum access key é necessário no container.
- Não existia health endpoint. O Actuator foi adicionado e `/actuator/health` fica público sem detalhes; os demais endpoints continuam protegidos e não são expostos.

O backend publica mensagens JSON no RabbitMQ para o microserviço de e-mail, não chama uma API HTTP desse serviço. A rede Compose `chronos` é local a esta EC2. Quando o projeto do e-mail for obtido, adicione-o ao mesmo Compose/rede, ou configure RabbitMQ remoto e DNS acessível; não há imagem, caminho, consumer ou schema de fila presumidos neste repositório.

## Variáveis necessárias

Copie `.env.example` para `.env` e substitua os exemplos. Todas as variáveis abaixo devem estar preenchidas para o `deploy.sh`:

| Variável | Uso |
| --- | --- |
| `DB_USERNAME`, `DB_PASSWORD` | Usuário da aplicação criado pelo container MySQL |
| `MYSQL_ROOT_PASSWORD` | Senha de administração inicial do MySQL |
| `JWT_SECRET` | Segredo JWT, mínimo 32 caracteres |
| `CRYPTO_ENCRYPTION_KEY` | Chave estável (mínimo 32 caracteres) usada pelo AES no backend |
| `REDIS_PASSWORD` | Senha do Redis |
| `RABBITMQ_USERNAME`, `RABBITMQ_PASSWORD`, `RABBITMQ_VIRTUAL_HOST` | Usuário, senha e vhost da conexão interna |
| `EMAIL_RABBITMQ_EXCHANGE`, `EMAIL_RABBITMQ_ROUTING_KEY`, `EMAIL_SENDER_ADDRESS`, `BACKEND_BIND_ADDRESS` | Configuração do publisher e endereço de bind do backend |
| `AWS_S3_BUCKET`, `AWS_REGION` | Bucket privado e região. A instância precisa de Instance Profile com permissão S3 necessária |

O script aplica `docker-compose.aws.yml` automaticamente quando esse arquivo existe ao lado do Compose principal. Esse arquivo não está presente neste repositório; mantenha-o no diretório de deploy se o CloudFormation depender dele. Redis sem senha não é aceito pelo deploy.

**Preservação de dados criptografados:** antes de migrar uma instalação existente, defina `CRYPTO_ENCRYPTION_KEY` como o valor exato usado para cifrar os dados atuais. Trocar a chave impede a leitura de biometria previamente cifrada. Guarde-a de forma persistente e segura; não rotacione sem migração dos dados.

Proteja o `.env` (`chmod 600 .env` no Linux) e não o versione. Em produção, injete os valores por secret store/parâmetro seguro autorizado para a Instance Profile existente ou por mecanismo seguro do pipeline. Nunca grave secrets em UserData em texto claro (UserData pode ser consultado por operadores e ferramentas AWS). Não são necessárias credenciais AWS no `.env`.

## Teste local

Requer Docker Engine/Desktop com Docker Compose v2. O SQL inicial contém DDL e dados de configuração e roda somente quando o volume MySQL ainda não existe.

```bash
cp .env.example .env
# Edite .env com valores locais aleatórios e uma chave de criptografia apropriada.
chmod 600 .env
./deploy.sh
curl --fail http://localhost:8080/actuator/health
docker compose ps
docker compose logs -f backend
```

No Windows, copie o exemplo para `.env` e rode `docker compose up -d --build`; o script `deploy.sh` foi escrito para Bash/Linux. Para parar sem apagar dados: `docker compose down`. Não use `down -v`; volumes `mysql_data` e `redis_data` são persistentes. O SQL de inicialização não atualiza um volume preexistente. Para atualizações, aplique migrações compatíveis de forma controlada; Hibernate está configurado com `validate`.

## Migração UTF-8 e dados existentes

Para uma instalação existente, faça backup consistente e aplique uma vez `database/migrations/2026-12-06-utf8-vinculos-turmas.sql` em janela de manutenção. A migração converte as colunas textuais para `utf8mb4`, desfaz uma camada de mojibake somente em valores com marcadores `Ã`/`Â`, tira matrículas e datas de membro de pessoas de Público Externo e preserva turmas duplicadas renomeando todas exceto a menor ID antes de criar o índice único. Confira o backup e compare as contagens antes/depois. Não reexecute: a criação do índice é deliberadamente uma operação de migração única.

O banco de uma instalação nova recebe charset/collation explícitos no SQL e no servidor MySQL; a aplicação também fixa UTF-8 na resposta HTTP e no Connector/J. O SQL inicial não apaga mais o schema antes de criar a estrutura.

## Produção: TLS e documentação

Swagger e `/v3/api-docs` ficam desativados por padrão (`SWAGGER_ENABLED=false`) e as rotas de documentação exigem autenticação se forem habilitadas. Mantenha a variável falsa em produção. O cadastro `POST /auth/register` exige JWT com perfil Administrador; para bootstrap, use o administrador já criado pela carga inicial ou provisionamento operacional SQL controlado com hash BCrypt gerado pelo backend, sem expor senha em script/repositório.

Este repositório não contém CloudFormation, configuração do Load Balancer, Nginx nem acesso à conta AWS, então não é possível instalar certificado ou editar listeners aqui. Na implantação, associe certificado válido ao listener HTTPS/443 do Load Balancer, redirecione HTTP/80 para HTTPS/443 e restrinja o Security Group do backend para aceitar 8080 somente do Security Group do Load Balancer. Defina `BACKEND_BIND_ADDRESS` para o IP privado da instância no ambiente AWS; o padrão local agora é loopback.

## Contratos atualizados para o front

- `PUT /aulas/{id}` está disponível; `data_aula` usa `yyyy-MM-dd`, `hora_inicio` e `hora_fim` aceitam `HH:mm` ou `HH:mm:ss`. Horário inválido retorna 400 e sobreposição de instrutor/turma retorna 409.
- `POST /turmas` e `PUT /turmas/{id}` aceitam os rótulos `Não Iniciada`, `Em Andamento`, `Concluída`, `Inativa` e os identificadores canônicos `NAO_INICIADA`, `EM_ANDAMENTO`, `CONCLUIDA`, `INATIVA`. Respostas usam os rótulos legíveis. Nome repetido retorna 409.
- `POST /temas-aula` aceita `titulo_tema` obrigatório e `id_materia`/`ordem_prevista` opcionais. Sem matéria, usa a primeira matéria cadastrada; sem ordem, usa a próxima ordem daquela matéria. Para controle explícito, envie os três campos. Exemplo: `{"titulo_tema":"Ética e cidadania","id_materia":1,"ordem_prevista":21}`. Título em branco retorna 400; duplicidade retorna 409. Cadastre matérias em `POST /materias` com `{"nome":"Filosofia para Viver","id_nivel":1}`.
- Erros seguem `{"status":409,"message":"...","path":"...","timestamp":"..."}` com status 400 (validação), 401 (credenciais inválidas/autenticação ausente), 403 (sem permissão), 404 (rota/recurso ausente) ou 409 (conflito/duplicidade).
- Os filtros/listas de vínculos agora usam IDs do seed: 1 Público Externo, 2 Provacionista, 3 Membro, 4 Membro Força Viva. `/pessoas/instrutores` inclui todos os membros Força Viva ativos; Público Externo não é elegível para matrícula.

## Implantação na EC2 Ubuntu 24.04

1. Configure o Security Group da instância privada para aceitar TCP/8080 apenas do Security Group do Load Balancer. Não abra 3306, 6379, 5672 ou 15672. A porta de API publicada no host deve ser alcançável no IP privado `10.20.2.10`; o Nginx encaminha `/api/` conforme a configuração existente e deve remover o prefixo `/api`, como indicado no README.
2. UserData instala Docker Engine e o plugin oficial Compose v2 pelo repositório Docker para Ubuntu 24.04, instala Git, cria `/opt/chronos`, clona/atualiza os repositórios e aplica `.env` com permissão `0600` usando o mecanismo de secrets selecionado. Evite embutir secrets no template ou script UserData.
3. No diretório do backend, execute `sudo ./deploy.sh`. O script valida dependências e variáveis sem executar o conteúdo de `.env`, valida a configuração Compose, atualiza imagens publicadas, constrói/inicia os serviços, espera a saúde real dos containers e imprime estado/logs recentes em erro. Se `docker-compose.aws.yml` existir, usa ambos os arquivos.
4. Confirme `curl http://10.20.2.10:8080/actuator/health` na instância e teste a rota através do Load Balancer. Verifique permissão S3 da Instance Profile e conectividade do serviço de e-mail no RabbitMQ.

### Sugestões para o CloudFormation

Não há template CloudFormation neste repositório, portanto nenhuma infraestrutura AWS foi alterada. No UserData existente, use etapas idempotentes: instalar Docker/Compose v2, adicionar o usuário de deploy ao grupo Docker (ou executar via sudo), criar diretório, clonar/atualizar os repositórios, obter secrets sem imprimi-los, gravar `.env` com modo `0600`, chamar `deploy.sh` e falhar o bootstrap se `curl` ao health endpoint falhar. Para clonar repositórios privados, forneça acesso de leitura por mecanismo aprovado, sem token no template. Reutilize a Instance Profile já associada; confira que ela permite ler o secret escolhido e as ações S3 estritamente necessárias. Não crie role/rede nova. Mantenha o Security Group de backend privado e restrinja TCP/8080 ao Load Balancer.

O UserData deve aguardar a instalação/deploy e verificar a saúde real da API, não apenas a existência de containers. Considere que `docker compose up -d` pode retornar antes de o backend ficar saudável; `deploy.sh` aguarda o healthcheck.

## Pendências de integração

- Confirmar a fila `email.send.queue`, tipo da exchange, durabilidade e binding com o microserviço de e-mail. O backend atual só publica para exchange/routing key; não declara fila.
- Definir como o repositório/consumer de e-mail será disponibilizado na mesma rede Docker (ou informar o hostname/porta se ficará fora desta EC2). Este repo não inventa a imagem ou diretório desse projeto.
- Definir o provedor seguro e permissões para os secrets de deploy. Nenhum secret store ou CloudFormation template foi encontrado neste repo.
- Confirmar IAM/S3: nome do bucket, região e permissões exatas da Instance Profile.

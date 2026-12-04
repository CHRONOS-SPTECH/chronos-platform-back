# Chamada de eventos

## Escopo

A lista esperada vem de `participacao_evento`. A chamada atualiza `compareceu` e, para alunos ausentes, pode guardar uma justificativa simples (até 500 caracteres). Participantes com vínculo Público Externo aparecem em uma seção própria e não recebem justificativa.

`compareceu = null` significa pendente; `true` significa presente; `false` significa não presente. Novas participações começam pendentes.

## Endpoints

- `GET /eventos/{id}/chamada`: retorna alunos e público externo em listas separadas, incluindo situação e justificativa.
- `PUT /eventos/{id}/chamada`: salva uma ou mais marcações. O formato suporta salvamento individual automático e marcação em lote; repetir a mesma requisição é seguro.

Exemplo de gravação:

```json
{
  "participantes": [
    { "id_pessoa": 17, "compareceu": true },
    { "id_pessoa": 22, "compareceu": false, "justificativa": "Atestado médico" }
  ]
}
```

A chamada só aceita gravações entre a data do evento e 30 dias depois. O endpoint de leitura informa `pode_editar` para a interface controlar o formulário.

### Confirmação biométrica opcional

Clientes que optarem por reconhecimento facial podem enviar o descritor capturado para `POST /eventos/{id}/chamada/biometria`. O backend compara o vetor somente com as biometrias criptografadas das pessoas inscritas no evento. A chamada manual continua disponível e funciona sem biometria.

Requisição (vetor de 1 a 512 números):

```json
{ "vetorBiometrico": [0.12, -0.08, 0.97] }
```

Correspondência aceita (HTTP 200):

```json
{
  "correspondente": true,
  "id_pessoa": 17,
  "nome": "Nome da pessoa",
  "similaridade": 0.93,
  "limite_similaridade": 0.85,
  "compareceu": true,
  "motivo": null
}
```

Sem correspondência, retorna HTTP 200 com `correspondente: false`, `id_pessoa`, `nome` e `compareceu` nulos, e `motivo: "sem_correspondencia"`. Sem biometria entre os inscritos, o motivo é `"nenhuma_biometria_cadastrada"`. Em ambos os casos, nenhuma presença é alterada. `similaridade` contém o melhor escore calculado, quando disponível.

A comparação usa cosseno, e aceita vetores apenas quando o melhor escore é igual ou superior a `BIOMETRIA_SIMILARIDADE_LIMITE` (padrão `0.85`). A variável pode ser ajustada no ambiente; configure-a conforme o modelo que produz os descritores. Vetores cadastrados com dimensão diferente não correspondem. A confirmação respeita a janela de chamada: dia do evento até 30 dias depois.

## Limites desta API

O backend não mantém fila offline no dispositivo; a interface deve guardar alterações localmente enquanto estiver sem conexão e reenviá-las quando a rede voltar.

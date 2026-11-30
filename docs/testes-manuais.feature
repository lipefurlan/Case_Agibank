# language: pt
# Testes manuais do app Séries. Executar num aparelho ou emulador e anotar o resultado observado no README.

Funcionalidade: Lista de séries sem internet
  Cenário: Recuperar a lista depois de uma falha de rede
    Dado que o celular está em modo avião
    Quando eu abro o app
    Então vejo o aviso "Sem conexão" e a mensagem "Não foi possível carregar as séries"
    E vejo o botão "Tentar novamente"
    Quando eu desligo o modo avião
    E toco em "Tentar novamente"
    Então vejo o carregamento e depois a lista com as séries da busca "postman"

Funcionalidade: Detalhe da série
  Cenário: Abrir o detalhe, girar a tela e voltar
    Dado que a lista de séries foi carregada
    Quando eu toco em "Postman Pat"
    Então vejo o nome, a imagem, a sinopse sem tags HTML e a url da série
    Quando eu giro o celular para paisagem
    Então o detalhe continua na tela sem novo carregamento
    Quando eu toco em "Mais informações"
    Então a página da série no TVmaze abre no navegador
    Quando eu volto para o app e uso o voltar do sistema
    Então retorno para a lista de séries

Funcionalidade: Busca sem resultados
  Cenário: Buscar uma série que não existe
    Dado que a lista de séries foi carregada
    Quando eu toco em "Buscar série pelo nome"
    E digito "xyzabc123" (a busca roda enquanto digito)
    Então vejo o carregamento
    E depois vejo a tela de lista vazia com "Nenhuma série encontrada para “xyzabc123”"
    E o app não fecha nem mostra erro

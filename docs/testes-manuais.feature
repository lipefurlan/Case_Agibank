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

Funcionalidade: Rotação e detalhe da série
  Cenário: Girar a lista e abrir o detalhe em paisagem
    Dado que a lista de séries foi carregada em retrato
    Quando eu giro o celular para paisagem
    Então a lista, a busca e o Top 10 continuam na tela sem novo carregamento
    Quando eu toco em uma série
    Então o detalhe abre em paisagem com o nome, a imagem, a sinopse e os botões

Funcionalidade: Busca sem resultados
  Cenário: Buscar uma série que não existe
    Dado que a lista de séries foi carregada
    Quando eu toco em "Buscar série pelo nome"
    E digito "xyzabc123" (a busca roda enquanto digito)
    Então vejo o carregamento
    E depois vejo a tela de lista vazia com "Nenhuma série encontrada para “xyzabc123”"
    E o app não fecha nem mostra erro

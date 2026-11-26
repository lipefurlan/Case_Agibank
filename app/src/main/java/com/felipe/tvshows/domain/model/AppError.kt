package com.felipe.tvshows.domain.model

/**
 * Tipo do erro, sem texto. O ViewModel não conhece Context nem strings.xml;
 * quem escolhe a frase (em PT ou EN) é a tela.
 */
enum class ErrorKind { NETWORK, SERVER, UNKNOWN }

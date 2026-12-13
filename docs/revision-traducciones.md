# Revisión de traducciones por personas nativas [R-31]

Las 30 cadenas más visibles de cada idioma (primeras pantallas, pantalla principal, sorteo, notificaciones e invitación). Pide a una persona nativa que marque en la columna **OK** si suena natural, o que escriba su propuesta en **Corrección**. Los cambios se hacen en `app/src/main/res/values-xx/strings.xml`, con la misma clave.

Contexto para quien revise: Angelito KLK organiza un intercambio de regalos secreto (Secret Santa / amigo secreto). "Angelito" es un nombre propio y no se traduce; también es la persona a la que le regalas ("tu Angelito"). Tono cercano, tuteo (en portugués, "você"). `%1$s`, `%2$s`, `%d` son valores que pone la app y no se tocan.

Puntos que conviene mirar con atención:
- **Francés:** "tirage" para el sorteo y "Père Noël secret" para Secret Santa. Los espacios antes de `:` `?` `!` son espacios normales (pueden quedar al final de una línea).
- **Portugués (Brasil):** "Ver na %1$s" usa "na" (la Amazon, la Shein); con tiendas masculinas (o Walmart) quedaría "no". "Quem tirou quem" para "quién le regaló a quién".
- **Italiano:** "estrazione" para el sorteo y "Babbo Natale segreto". "Organizzo e basta" para "Solo organizo".

## Francés (`values-fr`)

| # | Clave | Español (original) | Francés | OK | Corrección |
|---|---|---|---|---|---|
| 1 | login_tagline | Tu intercambio de regalos, sin enredos | Ton échange de cadeaux, sans prise de tête | | |
| 2 | login_tab | Entrar | Connexion | | |
| 3 | signup_tab | Crear cuenta | Inscription | | |
| 4 | google_continue | Continuar con Google | Continuer avec Google | | |
| 5 | login_forgot_password | ¿Olvidaste tu contraseña? | Mot de passe oublié ? | | |
| 6 | login_terms_notice | Al continuar aceptas los %1$s y la %2$s | En continuant, tu acceptes les %1$s et la %2$s | | |
| 7 | intro_1_title | Crea o únete a un grupo | Crée ou rejoins un groupe | | |
| 8 | intro_1_body | (explica qué es el Angelito) | Angelito, c’est le Père Noël secret de la République dominicaine. Organise-le pour ta famille, tes amis ou ton travail, ou rejoins celui de quelqu’un avec son code. | | |
| 9 | intro_4_body | Abre tu angelito, mira su lista de deseos y prepara el regalo… | Ton Angelito, c’est la personne à qui tu offres un cadeau. Ouvre-le, regarde sa liste d’envies et prépare le cadeau. On te le rappellera quand le jour approchera ! | | |
| 10 | home_title | Mis grupos | Mes groupes | | |
| 11 | home_empty_title | No tienes grupos aún | Tu n’as pas encore de groupe | | |
| 12 | home_empty_body | Crea un grupo para organizar tu Angelito… | Crée un groupe pour organiser ton Angelito, ou rejoins celui de ta famille ou de tes amis avec le code qu’ils t’ont envoyé. | | |
| 13 | home_new_group | Nuevo grupo | Nouveau groupe | | |
| 14 | join_title | Unirme a un grupo | Rejoindre un groupe | | |
| 15 | join_button | Solicitar unirme | Demander à rejoindre | | |
| 16 | my_request_waiting | ⏳ Esperando aprobación | ⏳ En attente d’approbation | | |
| 17 | home_next_draw | Siguiente paso: realizar el sorteo | Prochaine étape : faire le tirage | | |
| 18 | next_step_label | SIGUIENTE PASO | PROCHAINE ÉTAPE | | |
| 19 | step_draw_title | Todo listo para sortear | Tout est prêt pour le tirage | | |
| 20 | detail_draw | Realizar sorteo | Faire le tirage | | |
| 21 | draw_sheet_title | ¿Realizar el sorteo? | Faire le tirage ? | | |
| 22 | draw_sheet_point_secret | Cada uno verá solo a quién le regala. Tú tampoco verás el sorteo. | Chacun verra seulement à qui il offre. Toi non plus, tu ne verras pas le tirage. | | |
| 23 | detail_see_angelito | Ver mi angelito | Voir mon Angelito | | |
| 24 | angelito_body | Toca para descubrir a quién le regalas. Nadie más lo puede ver. | Touche pour découvrir à qui tu offres un cadeau. Personne d’autre ne peut le voir. | | |
| 25 | detail_assignment_secret | Recuerda: es un secreto, ¡no se lo digas a nadie! | Souviens-toi : c’est un secret, ne le dis à personne ! | | |
| 26 | wishlist_mine | Mi lista de deseos | Ma liste d’envies | | |
| 27 | step_invite_whatsapp | Compartir por WhatsApp | Partager sur WhatsApp | | |
| 28 | invite_message (1.ª línea) | 🎁 ¡Te invitaron a un Angelito! 🎁 | 🎁 Tu es invité à un Angelito (Père Noël secret) ! 🎁 | | |
| 29 | draw_notice_drawn_title | ¡Ya se hizo el sorteo! 🎁 | Le tirage est fait ! 🎁 | | |
| 30 | reminder_tomorrow_title | ¡Mañana es el intercambio! 🎄 | L’échange, c’est demain ! 🎄 | | |

## Portugués de Brasil (`values-pt-rBR`)

| # | Clave | Español (original) | Portugués | OK | Corrección |
|---|---|---|---|---|---|
| 1 | login_tagline | Tu intercambio de regalos, sin enredos | Sua troca de presentes, sem complicação | | |
| 2 | login_tab | Entrar | Entrar | | |
| 3 | signup_tab | Crear cuenta | Cadastrar | | |
| 4 | google_continue | Continuar con Google | Continuar com o Google | | |
| 5 | login_forgot_password | ¿Olvidaste tu contraseña? | Esqueceu a senha? | | |
| 6 | login_terms_notice | Al continuar aceptas los %1$s y la %2$s | Ao continuar, você aceita os %1$s e a %2$s | | |
| 7 | intro_1_title | Crea o únete a un grupo | Crie ou entre em um grupo | | |
| 8 | intro_1_body | (explica qué es el Angelito) | Angelito é como chamamos o amigo secreto na República Dominicana. Organize o da sua família, dos amigos ou do trabalho, ou entre no de alguém com o código. | | |
| 9 | intro_4_body | Abre tu angelito, mira su lista de deseos y prepara el regalo… | Seu Angelito é a pessoa para quem você dá presente. Abra, veja a lista de desejos e prepare o presente. A gente avisa quando o dia estiver chegando! | | |
| 10 | home_title | Mis grupos | Meus grupos | | |
| 11 | home_empty_title | No tienes grupos aún | Você ainda não tem grupos | | |
| 12 | home_empty_body | Crea un grupo para organizar tu Angelito… | Crie um grupo para organizar seu Angelito, ou entre no da sua família ou dos seus amigos com o código que te mandaram. | | |
| 13 | home_new_group | Nuevo grupo | Novo grupo | | |
| 14 | join_title | Unirme a un grupo | Entrar em um grupo | | |
| 15 | join_button | Solicitar unirme | Pedir para entrar | | |
| 16 | my_request_waiting | ⏳ Esperando aprobación | ⏳ Aguardando aprovação | | |
| 17 | home_next_draw | Siguiente paso: realizar el sorteo | Próximo passo: fazer o sorteio | | |
| 18 | next_step_label | SIGUIENTE PASO | PRÓXIMO PASSO | | |
| 19 | step_draw_title | Todo listo para sortear | Tudo pronto para sortear | | |
| 20 | detail_draw | Realizar sorteo | Fazer sorteio | | |
| 21 | draw_sheet_title | ¿Realizar el sorteo? | Fazer o sorteio? | | |
| 22 | draw_sheet_point_secret | Cada uno verá solo a quién le regala. Tú tampoco verás el sorteo. | Cada um vai ver só quem tirou. Nem você vai ver o sorteio. | | |
| 23 | detail_see_angelito | Ver mi angelito | Ver meu Angelito | | |
| 24 | angelito_body | Toca para descubrir a quién le regalas. Nadie más lo puede ver. | Toque para descobrir para quem você dá presente. Ninguém mais pode ver. | | |
| 25 | detail_assignment_secret | Recuerda: es un secreto, ¡no se lo digas a nadie! | Lembre-se: é segredo, não conte para ninguém! | | |
| 26 | wishlist_mine | Mi lista de deseos | Minha lista de desejos | | |
| 27 | step_invite_whatsapp | Compartir por WhatsApp | Compartilhar no WhatsApp | | |
| 28 | invite_message (1.ª línea) | 🎁 ¡Te invitaron a un Angelito! 🎁 | 🎁 Você foi convidado para um Angelito (amigo secreto)! 🎁 | | |
| 29 | draw_notice_drawn_title | ¡Ya se hizo el sorteo! 🎁 | O sorteio foi feito! 🎁 | | |
| 30 | reminder_tomorrow_title | ¡Mañana es el intercambio! 🎄 | A troca é amanhã! 🎄 | | |

## Italiano (`values-it`)

| # | Clave | Español (original) | Italiano | OK | Corrección |
|---|---|---|---|---|---|
| 1 | login_tagline | Tu intercambio de regalos, sin enredos | Il tuo scambio di regali, senza complicazioni | | |
| 2 | login_tab | Entrar | Accedi | | |
| 3 | signup_tab | Crear cuenta | Registrati | | |
| 4 | google_continue | Continuar con Google | Continua con Google | | |
| 5 | login_forgot_password | ¿Olvidaste tu contraseña? | Hai dimenticato la password? | | |
| 6 | login_terms_notice | Al continuar aceptas los %1$s y la %2$s | Continuando accetti i %1$s e l’%2$s | | |
| 7 | intro_1_title | Crea o únete a un grupo | Crea o entra in un gruppo | | |
| 8 | intro_1_body | (explica qué es el Angelito) | Angelito è il Babbo Natale segreto della Repubblica Dominicana. Organizzalo per la tua famiglia, gli amici o il lavoro, oppure entra in quello di qualcun altro con il suo codice. | | |
| 9 | intro_4_body | Abre tu angelito, mira su lista de deseos y prepara el regalo… | Il tuo Angelito è la persona a cui fai il regalo. Aprilo, guarda la sua lista dei desideri e prepara il regalo. Ti avviseremo quando si avvicina il giorno! | | |
| 10 | home_title | Mis grupos | I miei gruppi | | |
| 11 | home_empty_title | No tienes grupos aún | Non hai ancora gruppi | | |
| 12 | home_empty_body | Crea un grupo para organizar tu Angelito… | Crea un gruppo per organizzare il tuo Angelito, oppure entra in quello della tua famiglia o dei tuoi amici con il codice che ti hanno mandato. | | |
| 13 | home_new_group | Nuevo grupo | Nuovo gruppo | | |
| 14 | join_title | Unirme a un grupo | Entra in un gruppo | | |
| 15 | join_button | Solicitar unirme | Chiedi di entrare | | |
| 16 | my_request_waiting | ⏳ Esperando aprobación | ⏳ In attesa di approvazione | | |
| 17 | home_next_draw | Siguiente paso: realizar el sorteo | Prossimo passo: fare l’estrazione | | |
| 18 | next_step_label | SIGUIENTE PASO | PROSSIMO PASSO | | |
| 19 | step_draw_title | Todo listo para sortear | Tutto pronto per l’estrazione | | |
| 20 | detail_draw | Realizar sorteo | Fai l’estrazione | | |
| 21 | draw_sheet_title | ¿Realizar el sorteo? | Fare l’estrazione? | | |
| 22 | draw_sheet_point_secret | Cada uno verá solo a quién le regala. Tú tampoco verás el sorteo. | Ognuno vedrà solo a chi fa il regalo. Nemmeno tu vedrai l’estrazione. | | |
| 23 | detail_see_angelito | Ver mi angelito | Vedi il mio Angelito | | |
| 24 | angelito_body | Toca para descubrir a quién le regalas. Nadie más lo puede ver. | Tocca per scoprire a chi fai il regalo. Nessun altro può vederlo. | | |
| 25 | detail_assignment_secret | Recuerda: es un secreto, ¡no se lo digas a nadie! | Ricorda: è un segreto, non dirlo a nessuno! | | |
| 26 | wishlist_mine | Mi lista de deseos | La mia lista dei desideri | | |
| 27 | step_invite_whatsapp | Compartir por WhatsApp | Condividi su WhatsApp | | |
| 28 | invite_message (1.ª línea) | 🎁 ¡Te invitaron a un Angelito! 🎁 | 🎁 Sei invitato a un Angelito (Babbo Natale segreto)! 🎁 | | |
| 29 | draw_notice_drawn_title | ¡Ya se hizo el sorteo! 🎁 | L’estrazione è fatta! 🎁 | | |
| 30 | reminder_tomorrow_title | ¡Mañana es el intercambio! 🎄 | Lo scambio è domani! 🎄 | | |

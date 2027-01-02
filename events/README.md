# Eventos da Hyoka

O Launcher lê `hyoka.json` para saber até quando o código de cada evento vale, e busca a chave dele nos arquivos da release `hyoka-events`.

- `ends`: quando o evento acaba, em UTC (Brasília + 3 h). Dá para mudar o prazo só editando este arquivo, sem lançar outro APK.
- `open`: vira `false` sozinho quando o evento acaba.

O workflow **Eventos da Hyoka** confere o relógio de hora em hora (a cada 10 minutos na noite do fim). Na hora marcada ele apaga `<id>.key` da release: a partir daí o código não abre mais nada, nem num APK modificado.

`<id>_v1.pack` é a skin criptografada, e fica aqui nesta pasta: o Launcher baixa dela. Ela continua lá para quem resgatou a tempo, e sem a chave não serve para nada.

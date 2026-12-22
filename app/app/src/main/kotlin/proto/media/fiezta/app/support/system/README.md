# support/system

Um utilitário independente de plataforma, sem `androidx`, sem `R`, sem import do app.

- **`UnlockUtils.unlock(activity)`** — hack de root, específico deste app: usa
  `libsuperuser.Shell.SU` para editar o banco `phenotype.db` do Google Play Services e incluir o
  `packageName` do app na whitelist (`app_white_list`) que o Android Auto oficial consulta antes
  de mostrar qualquer app de terceiro. Exige superusuário disponível (`Shell.SU.available()`);
  sem root, só mostra um `Toast` e sai. **Não é reaproveitável em outro app sem mudar a lógica**
  — a lista de pacotes que ele grava inclui `activity.applicationContext.packageName`, ou seja, o
  hack sempre libera quem o está chamando, não um pacote arbitrário passado por fora.

## Testes

Sem teste — é só efeito colateral sobre APIs do sistema
(`MediaDrm`/`Shell`/SQLite), não lógica que valha a pena isolar.

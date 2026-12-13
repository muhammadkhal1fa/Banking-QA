# Mutation Testing: Account.deposit() / withdraw()

Mutation testing part (Tasks 1-4) of the Software Testing term project.

- `src/main/java/banking/BankingSystemCodePackage.java`: the original banking code (unchanged)
- `src/test/java/banking/MutationTest.java`: the test suite (T01-T14), mutants M1-M16
  (M15 and M16 are equivalent), the kill table and the mutation score

## Run

From IntelliJ, open `MutationTest.java` and click the run arrow, or from this folder run:

```
mvn test
```

Mutation score = 100 x Killed / (Total - Equivalent) = 100 x 14 / (16 - 2) = 100 %

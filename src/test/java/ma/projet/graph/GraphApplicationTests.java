package ma.projet.graph;

import ma.projet.graph.entities.Compte;
import ma.projet.graph.entities.TypeCompte;
import ma.projet.graph.repositories.CompteRepository;
import ma.projet.graph.repositories.TransactionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.graphql.tester.AutoConfigureGraphQlTester;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.graphql.test.tester.GraphQlTester;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Date;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureGraphQlTester
@AutoConfigureMockMvc
class GraphApplicationTests {

    @Autowired
    private GraphQlTester graphQlTester;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CompteRepository compteRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    private Compte compte1;
    private Compte compte2;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        compteRepository.deleteAll();
        compte1 = compteRepository.save(new Compte(null, 1500.0, new Date(), TypeCompte.COURANT));
        compte2 = compteRepository.save(new Compte(null, 3000.0, new Date(), TypeCompte.EPARGNE));
    }

    @Test
    void testAllComptes() {
        String query = """
                query {
                    allComptes {
                        id
                        solde
                        dateCreation
                        type
                    }
                }
                """;

        graphQlTester.document(query)
                .execute()
                .path("allComptes")
                .entityList(Object.class)
                .hasSize(2);
    }

    @Test
    void testCompteByIdWithParameter() {
        String query = """
                query($id: ID) {
                    compteById(id: $id) {
                        id
                        solde
                        type
                    }
                }
                """;

        graphQlTester.document(query)
                .variable("id", compte1.getId())
                .execute()
                .path("compteById.solde").entity(Double.class).isEqualTo(1500.0)
                .path("compteById.type").entity(String.class).isEqualTo("COURANT");
    }

    @Test
    void testCompteByIdNotFoundReturnsCustomError() {
        String query = """
                query {
                    compteById(id: 9999) {
                        id
                        solde
                        type
                    }
                }
                """;

        graphQlTester.document(query)
                .execute()
                .errors()
                .expect(error -> "Compte 9999 not found".equals(error.getMessage()));
    }

    @Test
    void testSaveCompteSupportsBothDateFormatsAndOmittedDate() {
        String mutationDash = """
                mutation {
                    saveCompte(compte: {
                        solde: 2000.0,
                        dateCreation: "2024-11-18",
                        type: EPARGNE
                    }) {
                        id
                        solde
                        dateCreation
                        type
                    }
                }
                """;

        graphQlTester.document(mutationDash)
                .execute()
                .path("saveCompte.solde").entity(Double.class).isEqualTo(2000.0)
                .path("saveCompte.dateCreation").entity(String.class).isEqualTo("2024-11-18")
                .path("saveCompte.type").entity(String.class).isEqualTo("EPARGNE");

        String mutationSlash = """
                mutation {
                    saveCompte(compte: {
                        solde: 1500.0,
                        dateCreation: "2024/11/18",
                        type: COURANT
                    }) {
                        id
                        solde
                        dateCreation
                        type
                    }
                }
                """;

        graphQlTester.document(mutationSlash)
                .execute()
                .path("saveCompte.solde").entity(Double.class).isEqualTo(1500.0)
                .path("saveCompte.dateCreation").entity(String.class).isEqualTo("2024-11-18")
                .path("saveCompte.type").entity(String.class).isEqualTo("COURANT");
    }

    @Test
    void testTotalSolde() {
        String query = """
                query {
                    totalSolde {
                        count
                        sum
                        average
                    }
                }
                """;

        graphQlTester.document(query)
                .execute()
                .path("totalSolde.count").entity(Integer.class).isEqualTo(2)
                .path("totalSolde.sum").entity(Double.class).isEqualTo(4500.0)
                .path("totalSolde.average").entity(Double.class).isEqualTo(2250.0);
    }

    @Test
    void testTransactionsAndDynamicBalanceAndStats() {
        String addDepot = """
                mutation($compteId: ID) {
                    addTransaction(transaction: {
                        compteId: $compteId,
                        montant: 500.0,
                        date: "2024/11/18",
                        type: DEPOT
                    }) {
                        id
                        montant
                        date
                        type
                        compte {
                            id
                            solde
                        }
                    }
                }
                """;

        graphQlTester.document(addDepot)
                .variable("compteId", compte1.getId())
                .execute()
                .path("addTransaction.montant").entity(Double.class).isEqualTo(500.0)
                .path("addTransaction.date").entity(String.class).isEqualTo("2024-11-18")
                .path("addTransaction.type").entity(String.class).isEqualTo("DEPOT")
                .path("addTransaction.compte.solde").entity(Double.class).isEqualTo(2000.0);

        String addRetrait = """
                mutation($compteId: ID) {
                    addTransaction(transaction: {
                        compteId: $compteId,
                        montant: 200.0,
                        date: "2024-11-19",
                        type: RETRAIT
                    }) {
                        id
                        montant
                        type
                        compte {
                            id
                            solde
                        }
                    }
                }
                """;

        graphQlTester.document(addRetrait)
                .variable("compteId", compte1.getId())
                .execute()
                .path("addTransaction.type").entity(String.class).isEqualTo("RETRAIT")
                .path("addTransaction.compte.solde").entity(Double.class).isEqualTo(1800.0);

        String compteTransactionsQuery = """
                query($id: ID) {
                    compteTransactions(id: $id) {
                        id
                        montant
                        date
                        type
                    }
                }
                """;

        graphQlTester.document(compteTransactionsQuery)
                .variable("id", compte1.getId())
                .execute()
                .path("compteTransactions")
                .entityList(Object.class)
                .hasSize(2);

        String allTransactionsQuery = """
                query {
                    allTransactions {
                        id
                        montant
                        type
                    }
                }
                """;

        graphQlTester.document(allTransactionsQuery)
                .execute()
                .path("allTransactions")
                .entityList(Object.class)
                .hasSize(2);

        String statsQuery = """
                query {
                    transactionStats {
                        count
                        sumDepots
                        sumRetraits
                    }
                }
                """;

        graphQlTester.document(statsQuery)
                .execute()
                .path("transactionStats.count").entity(Integer.class).isEqualTo(2)
                .path("transactionStats.sumDepots").entity(Double.class).isEqualTo(500.0)
                .path("transactionStats.sumRetraits").entity(Double.class).isEqualTo(200.0);
    }

    @Test
    void testEmptyStatsDoNotThrowNullPointer() {
        transactionRepository.deleteAll();
        compteRepository.deleteAll();

        graphQlTester.document("query { totalSolde { count sum average } }")
                .execute()
                .path("totalSolde.count").entity(Integer.class).isEqualTo(0)
                .path("totalSolde.sum").entity(Double.class).isEqualTo(0.0)
                .path("totalSolde.average").entity(Double.class).isEqualTo(0.0);

        graphQlTester.document("query { transactionStats { count sumDepots sumRetraits } }")
                .execute()
                .path("transactionStats.count").entity(Integer.class).isEqualTo(0)
                .path("transactionStats.sumDepots").entity(Double.class).isEqualTo(0.0)
                .path("transactionStats.sumRetraits").entity(Double.class).isEqualTo(0.0);
    }

    @Test
    void testHttpGraphqlAndGraphiqlEndpoints() throws Exception {
        mockMvc.perform(get("/graphiql"))
                .andExpect(status().is3xxRedirection());

        mockMvc.perform(post("/graphql")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"query\":\"{ totalSolde { count sum average } }\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalSolde.count").value(2))
                .andExpect(jsonPath("$.data.totalSolde.sum").value(4500.0))
                .andExpect(jsonPath("$.data.totalSolde.average").value(2250.0));
    }
}

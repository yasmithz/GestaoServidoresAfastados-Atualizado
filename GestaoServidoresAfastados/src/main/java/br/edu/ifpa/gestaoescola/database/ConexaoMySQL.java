package br.edu.ifpa.gestaoescola.database;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.LinkedHashSet;
import java.util.Properties;

public class ConexaoMySQL {
    private static Properties configuracaoLocal() throws SQLException {
        var caminhos = new LinkedHashSet<Path>();
        Path atual = Path.of("").toAbsolutePath();
        caminhos.add(atual.resolve("config/database.local.properties"));
        caminhos.add(atual.resolve("GestaoServidoresAfastados/config/database.local.properties"));
        try {
            Path classes = Path.of(ConexaoMySQL.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            // IntelliJ e Maven podem iniciar o processo em diretórios diferentes.
            for (Path pasta = classes; pasta != null; pasta = pasta.getParent()) {
                caminhos.add(pasta.resolve("config/database.local.properties"));
                if (pasta.getFileName() != null && pasta.getFileName().toString().equals("GestaoServidoresAfastados")) break;
            }
        } catch (Exception ignored) {
            // Permanece disponível a configuração pelo ambiente ou diretório atual.
        }
        for (Path caminho : caminhos) {
            if (Files.isRegularFile(caminho)) {
                var dados = new Properties();
                try (var entrada = Files.newInputStream(caminho)) {
                    dados.load(entrada);
                    return dados;
                } catch (IOException ex) {
                    throw new SQLException("Não foi possível ler config/database.local.properties.", ex);
                }
            }
        }
        return new Properties();
    }

    private static String valor(Properties local, String nome, String padrao) {
        String ambiente = System.getenv(nome);
        return ambiente != null ? ambiente : local.getProperty(nome, padrao);
    }

    public static Connection conectar() throws SQLException {
        Properties local = configuracaoLocal();
        String url = valor(local, "DB_URL", "jdbc:mysql://127.0.0.1:3306/gestao_servidores_afastados");
        String usuario = valor(local, "DB_USER", "root");
        String senha = valor(local, "DB_PASSWORD", null);
        if (senha == null) {
            throw new SQLException("Configure DB_PASSWORD no ambiente ou em config/database.local.properties.");
        }
        return DriverManager.getConnection(url, usuario, senha);
    }

    public static Connection getConnection() throws SQLException { return conectar(); }
}

package br.edu.ifpa.gestaoescola.database;
import java.sql.*;
public class ConexaoMySQL {
 public static Connection conectar() throws SQLException {
  String url=System.getenv().getOrDefault("DB_URL","jdbc:mysql://localhost:3306/gestao_servidores_afastados");
  String user=System.getenv().getOrDefault("DB_USER","root");
  String pass=System.getenv("DB_PASSWORD");
  if(pass==null) throw new SQLException("Defina DB_PASSWORD no ambiente antes de iniciar.");
  return DriverManager.getConnection(url,user,pass);
 }
 public static Connection getConnection() throws SQLException { return conectar(); }
}

package org.example;
import br.edu.ifpa.gestaoescola.database.ConexaoMySQL;
import java.util.Arrays;
public final class CriarUsuario {
 public static void main(String[] args) throws Exception {
  var console=System.console();
  if(console==null) throw new IllegalStateException("Execute em um terminal: java -cp ... org.example.CriarUsuario");
  String login=console.readLine("Login: ").trim(), nome=console.readLine("Nome: ").trim();
  char[] senha=console.readPassword("Senha (mínimo 12 caracteres): ");
  try {
   if(login.isBlank()||login.length()>80||nome.isBlank()||nome.length()>150||senha.length<12||senha.length>128) throw new IllegalArgumentException("Confira os tamanhos dos campos.");
   String hash=Seguranca.hash(senha);
   try(var c=ConexaoMySQL.conectar();var ps=c.prepareStatement("INSERT INTO usuario(nome,login,senha_hash) VALUES(?,?,?)")) {
    ps.setString(1,nome);ps.setString(2,login);ps.setString(3,hash);ps.executeUpdate();
   } console.printf("Usuário criado.%n");
  } finally { Arrays.fill(senha,'\0'); }
 }
}

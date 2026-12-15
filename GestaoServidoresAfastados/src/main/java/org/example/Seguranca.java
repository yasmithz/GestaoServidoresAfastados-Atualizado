package org.example;
import com.sun.net.httpserver.*;
import br.edu.ifpa.gestaoescola.database.ConexaoMySQL;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public final class Seguranca {
    private record Sessao(String csrf,long expira) {}
    private static final Map<String,Sessao> sessoes=new ConcurrentHashMap<>();
    private static final Map<String,long[]> tentativas=new ConcurrentHashMap<>();
    private static final SecureRandom random=new SecureRandom();
    private static final String FALSO=hash("senha-inexistente-para-tempo-constante".toCharArray());
    public static String hash(char[] senha) {
        byte[] salt=new byte[16]; random.nextBytes(salt);
        return "pbkdf2_sha256$600000$"+Base64.getEncoder().encodeToString(salt)+"$"+Base64.getEncoder().encodeToString(derivar(senha,salt,600000));
    }
    private static byte[] derivar(char[] s,byte[] salt,int n) {
        var spec=new PBEKeySpec(s,salt,n,256);
        try { return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded(); }
        catch (GeneralSecurityException e) { throw new IllegalStateException(e); }
        finally { spec.clearPassword(); }
    }
    public static boolean verificar(char[] senha,String hash) {
        try { var p=hash.split("\\$"); if(p.length!=4 || !p[0].equals("pbkdf2_sha256") || !p[1].equals("600000")) return false;
            return MessageDigest.isEqual(Base64.getDecoder().decode(p[3]),derivar(senha,Base64.getDecoder().decode(p[2]),600000));
        } catch (IllegalArgumentException e) { return false; }
    }
    private static String token() { byte[] b=new byte[32]; random.nextBytes(b); return Base64.getUrlEncoder().withoutPadding().encodeToString(b); }
    private static String cookie(HttpExchange e) {
        for(String h:e.getRequestHeaders().getOrDefault("Cookie",List.of())) for(String p:h.split(";")) if(p.trim().startsWith("SID=")) return p.trim().substring(4);
        return "";
    }
    private static Sessao sessao(HttpExchange e) {
        String id=cookie(e); var s=sessoes.get(id);
        if(s!=null && s.expira()>System.currentTimeMillis()) return s;
        sessoes.remove(id); return null;
    }
    public static void cabecalhos(HttpExchange e) {
        e.getResponseHeaders().set("Cache-Control","no-store");
        e.getResponseHeaders().set("X-Content-Type-Options","nosniff");
        e.getResponseHeaders().set("X-Frame-Options","DENY");
        e.getResponseHeaders().set("Referrer-Policy","same-origin");
    }
    public static boolean autorizar(HttpExchange e) throws IOException {
        cabecalhos(e); var s=sessao(e);
        if(s==null) { enviar(e,401,"Sessão expirada. Entre novamente.","text/plain"); return false; }
        if(!e.getRequestMethod().equals("GET") && !MessageDigest.isEqual(s.csrf().getBytes(StandardCharsets.UTF_8),Objects.toString(e.getRequestHeaders().getFirst("X-CSRF-Token"),"").getBytes(StandardCharsets.UTF_8))) {
            enviar(e,403,"Token de segurança inválido.","text/plain"); return false;
        } return true;
    }
    public static boolean autenticado(HttpExchange e) { return sessao(e)!=null; }
    public static void atender(HttpExchange e) throws IOException {
        cabecalhos(e);
        try {
            String path=e.getRequestURI().getPath();
            if(path.equals("/auth/sessao") && e.getRequestMethod().equals("GET")) {
                if(!autorizar(e)) return;
                enviar(e,200,"{\"csrf\":\""+sessao(e).csrf()+"\"}","application/json"); return;
            }
            if(path.equals("/auth/sair") && e.getRequestMethod().equals("POST")) {
                if(!autorizar(e)) return; sessoes.remove(cookie(e));
                e.getResponseHeaders().add("Set-Cookie","SID=; Path=/; HttpOnly; SameSite=Strict; Max-Age=0");
                enviar(e,200,"Até logo.","text/plain"); return;
            }
            if(!path.equals("/auth/login") || !e.getRequestMethod().equals("POST")) { enviar(e,404,"Rota não encontrada.","text/plain"); return; }
            // Header customizado impede submissão por formulário de outro site; não há CORS.
            if(!"painel".equals(e.getRequestHeaders().getFirst("X-Origem"))) { enviar(e,403,"Origem inválida.","text/plain"); return; }
            long agora=System.currentTimeMillis(); String ip=e.getRemoteAddress().getAddress().getHostAddress();
            long[] limite=tentativas.compute(ip,(k,v)->v==null||agora-v[1]>60000?new long[]{0,agora}:v);
            if(++limite[0]>10) { enviar(e,429,"Aguarde um minuto antes de tentar novamente.","text/plain"); return; }
            byte[] b=e.getRequestBody().readNBytes(4097); if(b.length>4096) { enviar(e,413,"Dados muito grandes.","text/plain"); return; }
            var d=com.google.gson.JsonParser.parseString(new String(b,StandardCharsets.UTF_8)).getAsJsonObject();
            String login=d.get("login").getAsString(); char[] senha=d.get("senha").getAsString().toCharArray();
            String salvo=FALSO; boolean existe=false;
            try(var c=ConexaoMySQL.conectar(); var ps=c.prepareStatement("SELECT senha_hash FROM usuario WHERE login=? AND ativo=TRUE")) {
                ps.setString(1,login); try(var rs=ps.executeQuery()) { if(rs.next()) { existe=true; salvo=rs.getString(1); } }
            }
            boolean ok=verificar(senha,salvo); Arrays.fill(senha,'\0');
            if(!ok || !existe) { enviar(e,401,"Usuário ou senha inválidos.","text/plain"); return; }
            sessoes.entrySet().removeIf(x->x.getValue().expira()<agora);
            sessoes.remove(cookie(e)); String id=token(); sessoes.put(id,new Sessao(token(),agora+1800000));
            e.getResponseHeaders().add("Set-Cookie","SID="+id+"; Path=/; HttpOnly; SameSite=Strict; Max-Age=1800");
            tentativas.remove(ip); enviar(e,200,"Login realizado.","text/plain");
        } catch(java.sql.SQLException ex) { enviar(e,503,"Banco indisponível. Confira a configuração.","text/plain"); }
        catch(RuntimeException ex) { enviar(e,400,"Dados inválidos.","text/plain"); }
        finally { e.close(); }
    }
    public static void enviar(HttpExchange e,int status,String texto,String tipo) throws IOException {
        byte[] b=texto.getBytes(StandardCharsets.UTF_8); e.getResponseHeaders().set("Content-Type",tipo+"; charset=UTF-8"); e.sendResponseHeaders(status,b.length); e.getResponseBody().write(b); e.close();
    }
}

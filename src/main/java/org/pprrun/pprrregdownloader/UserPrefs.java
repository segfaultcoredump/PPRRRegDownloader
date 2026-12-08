/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package org.pprrun.pprrregdownloader;

/**
 *
 * @author John Garner <segfaultcoredump@gmail.com>
 */
import java.io.File;
import java.util.HexFormat;
import java.util.prefs.Preferences;



/**
 *
 * @author John
 */
public class UserPrefs {
    /**
    * SingletonHolder is loaded on the first execution of Singleton.getInstance() 
    * or the first access to SingletonHolder.INSTANCE, not before.
    */
    
    Preferences prefs = Preferences.userRoot().node("PPRRRegDownloader");
    
    
    private static class SingletonHolder { 
            private static final UserPrefs INSTANCE = new UserPrefs();
    }

    public static UserPrefs getInstance() {
            return SingletonHolder.INSTANCE;
    }
    
    public void setPPRRScoreDir(File f) {
        prefs.put("PPRRScoreDir",f.getAbsolutePath());
    }
     
    
    public File getPPRRScoreDir(){
        File cwd = new File(prefs.get("PPRRScoreDir", System.getProperty("user.home")));
        if (cwd.exists() && cwd.isDirectory()){
            return cwd;
        } 

        return new File(System.getProperty("user.home"));
        
    }
    
    public void setGlobalPrefs(String key, String value){
        prefs.put(key, value);
    }
    
    public String getGlobalPrefs(String key){
        return prefs.get(key, "");
    }
    
    // Legacy (pre API-key-only) preference keys. Only API key/secret values
    // stored under these keys may be migrated; an email/password must not be.
    private static final String LEGACY_LOGIN_TYPE = "rsuLoginType";
    private static final String LEGACY_USERNAME = "rsuUsername";
    private static final String LEGACY_PASSWORD = "RSUPassword";

    private boolean legacyLoginWasApi() {
        return "API".equals(prefs.get(LEGACY_LOGIN_TYPE, ""));
    }

    // Uber simple obfuscation.
    // Don't rely on this to actually protect your secrets.
    private void putObfuscated(String key, String value) {
        prefs.put(key, HexFormat.of().formatHex(value.getBytes()));
    }

    private String getObfuscated(String key) {
        String hex = prefs.get(key, "");
        return hex.isEmpty() ? "" : new String(HexFormat.of().parseHex(hex));
    }

    // "V1" (legacy api_key/api_secret) or "V2" (rsu_api_key + X-RSU-API-SECRET).
    // Keys saved before the type was recorded are legacy V1 keys; with nothing
    // saved, default to V2.
    public void setRSUApiKeyType(String keyType) {
        prefs.put("rsuApiKeyType", keyType);
    }

    public String getRSUApiKeyType() {
        return prefs.get("rsuApiKeyType", getRSUApiKey().isEmpty() ? "V2" : "V1");
    }

    public void setRSUApiKey(String apiKey) {
        prefs.put("rsuApiKey", apiKey);
    }

    public String getRSUApiKey() {
        String apiKey = prefs.get("rsuApiKey", "");
        if (apiKey.isEmpty() && legacyLoginWasApi()) {
            return prefs.get(LEGACY_USERNAME, "");
        }
        return apiKey;
    }

    public void setRSUApiSecret(String secret) {
        putObfuscated("RSUApiSecret", secret);
    }

    public String getRSUApiSecret() {
        String secret = getObfuscated("RSUApiSecret");
        if (secret.isEmpty() && legacyLoginWasApi()) {
            return getObfuscated(LEGACY_PASSWORD);
        }
        return secret;
    }

    public void setRSUApiReg(String regToken) {
        prefs.put("rsuApiReg", regToken);
    }

    public String getRSUApiReg() {
        return prefs.get("rsuApiReg", "");
    }

    public void setRSUApiRegSecret(String regSecret) {
        putObfuscated("RSUApiRegSecret", regSecret);
    }

    public String getRSUApiRegSecret() {
        return getObfuscated("RSUApiRegSecret");
    }

    // Remove the old username/password login prefs so a stored RSU
    // password does not linger on disk.
    public void clearLegacyLoginPrefs() {
        prefs.remove(LEGACY_LOGIN_TYPE);
        prefs.remove(LEGACY_USERNAME);
        prefs.remove(LEGACY_PASSWORD);
    }

}

package com.speedrun.app;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import androidx.core.app.NotificationCompat;
import com.getcapacitor.Bridge;
import org.json.JSONObject;
import java.util.Locale;
public class GpsForegroundService extends Service {
    public static final String ACTION_START = "com.speedrun.app.START_GPS";
    public static final String ACTION_STOP = "com.speedrun.app.STOP_GPS";
    public static final String ACTION_PAUSE = "com.speedrun.app.PAUSE_GPS";
    public static final String ACTION_FINISH = "com.speedrun.app.FINISH_GPS";
    public static final String ACTION_OPEN = "com.speedrun.app.OPEN_APP";
    public static final String ACTION_CLOSE = "com.speedrun.app.CLOSE_NOTIF";
    public static void closeNotifStatic(){ try{ if(instance!=null){ instance.notifHidden=true; try{ android.app.NotificationManager nm=(android.app.NotificationManager) instance.getSystemService(NOTIFICATION_SERVICE); if(nm!=null) nm.cancel(NOTIF_ID); }catch(Exception ignored){} instance.stopForeground(true); } }catch(Exception ignored){} }
    private static final String CHANNEL_ID = "speedrun-gps";
    private static final int NOTIF_ID = 1001;
    private static Bridge bridge;
    private static GpsForegroundService instance;
    private static String lastNotif = "Speed Run - GPS ativo";
    private static String voiceGender = "feminina";
    private static int voiceEverySec = 60;
    private static int voiceEveryKm = 0;
    private static boolean voiceRunning = false;
    private static boolean voiceOff = false;
    private static double voiceDist = 0;
    private static int voiceElapsed = 0;
    private static String voiceMode = "motivacional";
    private static String svcSport = "Corrida";
    private static String voicePhrase = "";
    private static int voicePhraseSeq = -1;
    private static boolean voicePhraseUsed = true;
    private static java.util.ArrayList<Integer> motivaBag = new java.util.ArrayList<>();
    private static java.util.ArrayList<Integer> zoacaoBag = new java.util.ArrayList<>();
    private static String lastSvcPhrase = "";
    private static final String[] MOTIVA = {
        "Você consegue, bora!",
        "Um passo de cada vez, você tá indo muito bem!",
        "Foco no próximo quilômetro!",
        "Seu corpo é mais forte do que você pensa!",
        "Respira e segue, campeão!",
        "Cada quilômetro é uma vitória!",
        "Você já veio até aqui, não para agora!",
        "Bora, que o fim tá mais perto do que parece!",
        "Corre com o coração!",
        "Você é mais rápido do que ontem!",
        "Não desiste, o melhor ainda vem!",
        "Sente o vento, sente a vitória!",
        "Você nasceu pra correr!",
        "Mais um quilômetro pra conta!",
        "A dor passa, o orgulho fica!",
        "Bora, atleta!",
        "Seu ritmo tá ótimo, mantém!",
        "Orgulho de você, continua!",
        "Você tá voando!",
        "É isso aí, não para!",
        "Força, foco e fé!",
        "O sofá não vai sentir sua falta!",
        "Você tá escrevendo sua história!",
        "Corre que a meta te espera!",
        "Que orgulho, hein? Continua!",
        "Você é imparável!",
        "Só mais um pouquinho, vai!",
        "Lenda! Continua assim!",
        "Um quilômetro! A pizza vai ter que esperar, hoje quem vence é você!",
        "Você já saiu do sofá, e isso já é 90% da vitória!",
        "Bora! Cada passo é um pedaço de pizza a menos na consciência!",
        "Se você me ver desmaiado, pausa o GPS... brincadeira, eu tô bem, bora!",
        "Correr é terapia, e o asfalto não cobra por hora!",
        "Você não precisa ser rápido, só precisa ser mais rápido que o você de ontem!",
        "A primeira milha é mentira, depois disso o corpo entende!",
        "Você já sobreviveu a 100% dos seus piores treinos. Hoje não vai ser diferente!",
        "Ninguém se arrepende de ter ido correr. De ter ficado no sofá, vários!",
        "Bora, que o futuro você já tá orgulhoso de você agora!",
        "Seu corpo aguenta quase tudo, é a mente que precisa de treino!",
        "Corre agora, o lanche depois tem gosto de vitória!",
        "A dor passa, a selfie do treino fica!",
        "Você tá indo tão bem que até o sofá tá com inveja!",
        "Mais um quilômetro! A barriga tá ficando com medo de você!",
        "Bora! Hoje a preguiça perde, amanhã ela tenta de novo e perde de novo!",
        "Se correr fosse fácil, todo mundo fazia. Por isso você é especial!",
        "Tá cansado? Descansa no fim, não no meio!",
        "Cada quilômetro é uma resposta pra quem duvidou de você!",
        "Bora, campeão! O espelho vai te agradecer amanhã!"
    };
    private static final String[] ZOACAO = {
        "Vai, gordão, você não tá com nada!",
        "Vai, Leonel!",
        "Tá correndo ou passeando no shopping?",
        "Minha avó corre mais rápido que você!",
        "Isso aí é corrida ou caminhada de idoso?",
        "Bora, que a tartaruga já te passou!",
        "Tá com falta de ar por quê? Nem começou!",
        "Corre direito, parece que tá fugindo da conta!",
        "Vai, preguiça, mexe essas pernas!",
        "Se correr fosse crime, você tava inocente!",
        "Tá suando ou é o nervoso?",
        "Bora, que o sorvete tá te esperando no fim... e você tá longe!",
        "Que ritmo é esse? De lesma?",
        "Tá correndo de ré?",
        "Acorda, que o treino já começou faz tempo!",
        "Vai, molenga, bora!",
        "Seu tênis tá pedindo arrego!",
        "Tá cansado? Nem saiu do lugar!",
        "Corre, que o cachorro do vizinho tá mais rápido!",
        "Isso é corrida ou desfile?",
        "Bora, gordão, o pastel tá te esperando!",
        "Tá andando igual pinguim!",
        "Seu fôlego foi passear e não voltou!",
        "Vai, tartaruga ninja!",
        "Tá correndo ou procurando moeda no chão?",
        "Bora, que a cama não vai fugir!",
        "Que passada é essa? De passarela?",
        "Tá de férias? Porque o ritmo tá de descanso!",
        "Corre, que o ônibus já foi e você ficou!",
        "Vai, vai, que até o vento tá te passando!",
        "Tá treinando pra maratona do sofá?",
        "Bora, que o relógio tá rindo de você!",
        "Seu ritmo tá tão lento que o GPS achou que você parou!",
        "Tá correndo ou fugindo do treino?",
        "Vai, fera... fera cansada!",
        "Olha o fôlego, tá pedindo socorro!",
        "Bora, que a linha de chegada tá com saudade!",
        "Tá de brincadeira com esse ritmo, né?",
        "Corre, preguiça, corre!",
        "Vai, Leonel, mostra que você é brabo!",
        "Bora que o sofá tá te chamando!",
        "Um quilômetro! Tá vivo ainda? Bora!",
        "Tá correndo ou passeando com o vento? Bora, acelera!",
        "Um quilômetro! E você ainda tá respirando, milagre!",
        "Olha ele, correndo igual tartaruga com pressa!",
        "Se correr mais devagar, vai de ré! Bora!",
        "Tá ofegante aí? Respira, que falta pouco... ou muito, sei lá.",
        "O sofá tá com saudade de você, mas finge que não e continua!",
        "Corre, que o sorvete tá derretendo... brincadeira, não tem sorvete. Corre mesmo assim!",
        "Você tá correndo ou fugindo da conta de luz? Tanto faz, continua!",
        "Mais um quilômetro! Sua perna tá pedindo arrego e você nem liga, hein?",
        "Se fosse pra andar assim, tinha ficado em casa vendo TV!",
        "Bora, campeão de sofá! Mostra que você sabe correr também!",
        "Tá suando, tá cansado, tá quase... desistindo? Nem pensar, bora!",
        "Um quilômetro! A este ritmo você chega... um dia. Acelera!",
        "Olha o ritmo! Nem minha avó anda tão devagar... brincadeira, vovó, te amo!",
        "Respira fundo, solta o ar, e bora, que o fim tá longe mesmo!",
        "Você corre tão devagar que o GPS achou que você tinha parado!",
        "Tá com cara de quem vai parar no próximo poste. Não para!",
        "Bora, que quem para vira estátua! E estátua não sua!",
        "Mais um quilômetro pra conta! O tênis que lute!",
        "Se o cansaço bater, bate de volta! Continua!",
        "Tá indo bem... pra quem começou ontem! Brincadeira, bora que você tá voando!",
        "Um quilômetro! Já pode postar story dizendo que correu muito!",
        "Corre, corre, que a preguiça tá te alcançando!",
        "Você tá tão lento que a sombra te passou! Bora, acelera!",
        "Falta pouco! Pouco do quê, eu não sei, mas falta pouco!",
        "Tá ofegando igual cachorro no calor! Água e bora!",
        "Se desistir agora, o sofá vence. E o sofá não pode vencer!",
        "Olha o fôlego! Tá parecendo sanfona! Respira e segue!",
        "Mais um quilômetro! Sua meta tá rindo de você... mostra pra ela!",
        "Bora, que o vento tá te empurrando e você nem percebe!",
        "Tá correndo ou dançando? Tanto faz, o importante é não parar!",
        "Um quilômetro! E o corpo pedindo pra parar desde o primeiro metro!",
        "Se correr mais um pouco, vira atleta. Se parar, vira meme. Escolhe!",
        "Bora, que o próximo quilômetro é o que separa você do sofá!",
        "Tá cansado? O relógio também, e nem por isso ele parou!",
        "Se levantar garfo contasse como treino, você já era atleta olímpico!",
        "Minha barriga tá tão na frente que chega no fim antes de mim!",
        "Tá correndo ou carregando o buffet inteiro nas costas?",
        "Seu abdômen tá tão escondido que nem a polícia acha!",
        "Bora, que a pizza não vai se comer sozinha... quer dizer, vai sim, se você parar!",
        "Tá suando tanto que parece que tomou banho de roupa!",
        "Se correr fosse comer, você já tinha ganho maratona!",
        "Olha o ritmo! Até a máquina de salgadinho tá mais rápida!",
        "Seu contorno de giz ia ser um círculo perfeito!",
        "Tá ofegante ou tá mastigando o vento? Bora!",
        "Bora, que o cheesecake tá torcendo contra você!",
        "Se preguiça queimasse caloria, você tava magro já!",
        "Tá correndo ou rolando? Pergunta sincera!",
        "A cama tá te chamando, mas ignora, que ela é tóxica!",
        "Um quilômetro! A barriga chegou junto ou ficou no caminho?",
        "Se a meta fosse comer, você já tinha zerado o desafio!",
        "Tá andando igual gelatina no terremoto!",
        "Bora, que o espelho tá rindo e não é de admiração!",
        "Seu fôlego acabou antes do primeiro quilômetro, é sério isso?",
        "Corre, que o pastel tá fugindo de você de tanto medo... do seu ritmo!",
        "Tá treinando ou só passeando com a barriga?",
        "Se correr mais devagar, o GPS vai te mandar sentar!",
        "Olha ele, suando igual churrasco no domingo!",
        "A escada te viu subindo e pediu arrego!",
        "Bora, que a calça jeans já tá pedindo socorro!",
        "Seu ritmo tá tão lento que a formiga pediu ultrapassagem!",
        "Tá correndo ou fazendo pose pra selfie? Bora, mexe!",
        "Um quilômetro! E a barriga pedindo lanche desde o metro zero!",
        "Se desistir agora, a pizza vence. E a pizza já venceu demais!",
        "Bora, que o sofá e a geladeira fizeram complô contra você!"
    };
    private LocationManager locationManager;
    private android.hardware.SensorManager sensorManager;
    private android.hardware.Sensor pressureSensor;
    private android.hardware.SensorEventListener pressureListener;
    private Double svcBaroAlt = null; /* altitude barometrica: mais estavel que a do GPS p/ ganho de elevacao */
    private LocationListener listener;
    private boolean running = false;
    private TextToSpeech tts;
    private Handler voiceHandler;
    private int lastAnnouncedElapsed = 0;
    private long svcStartMs = 0;
    private long svcPausedMs = 0;
    private boolean svcPaused = false;
    private double svcDistKm = 0;
    private Location svcLastLoc = null;
    private int svcLastAnnouncedKm = -1;
    private int svcLastAnnouncedMin = -1;
    private boolean notifHidden = false;
    private int lastAnnouncedKm = -1;
    private long nextVoiceAtMs = 0;
    private int lastSyncedElapsed = -1;
    private long lastSyncWallMs = 0;
    public static void setBridge(Bridge b) { bridge = b; }
    public static void updateNotifStatic(String txt){ lastNotif = txt; try{ if(instance!=null && instance.notifHidden) return; }catch(Exception ignored){} try{ if(instance!=null) instance.updateNotification("Speed Run", txt); }catch(Exception ignored){} }
    public static void setVoiceConfigStatic(String json){
        try{
            if(json==null) return;
            JSONObject o = new JSONObject(json);
            if(o.has("gender")) voiceGender = o.getString("gender");
            if(o.has("sport")) svcSport = o.optString("sport", svcSport);
            if(o.has("everySec")) voiceEverySec = o.optInt("everySec", 60);
            if(o.has("everyKm")) voiceEveryKm = o.optInt("everyKm", 0);
            if(o.has("every")){ String ev=o.optString("every",""); if(ev.startsWith("min")){ try{ voiceEverySec=Integer.parseInt(ev.substring(3))*60; voiceEveryKm=0; }catch(Exception ignored){} } else if(ev.startsWith("km")){ try{ voiceEveryKm=Integer.parseInt(ev.substring(2)); voiceEverySec=0; }catch(Exception ignored){} } }
            if(o.has("paused") && instance!=null){ boolean p=o.optBoolean("paused", false); if(p && !instance.svcPaused){ instance.svcPaused=true; instance.svcPausedMs=System.currentTimeMillis(); } else if(!p && instance.svcPaused){ instance.svcPaused=false; if(instance.svcPausedMs>0){ instance.svcStartMs += (System.currentTimeMillis()-instance.svcPausedMs); instance.svcPausedMs=0; } } }
            voiceOff = o.optBoolean("voiceOff", "off".equals(o.optString("voiceEvery",""))); if(voiceOff){ voiceEverySec=0; voiceEveryKm=0; } else if(voiceEverySec<30) voiceEverySec=30;
            if(voiceOff && instance!=null && instance.tts!=null){ try{ instance.tts.stop(); }catch(Exception ignored){} }
            if(o.has("mode")) voiceMode = o.getString("mode");
            if(o.has("phrase")){ String ph=o.optString("phrase",""); int sq=o.optInt("phraseSeq",-1); if(ph!=null && !ph.isEmpty() && sq!=voicePhraseSeq){ voicePhrase=ph; voicePhraseSeq=sq; voicePhraseUsed=false; } }
            voiceRunning = o.optBoolean("running", false);
            if(o.has("dist")) voiceDist = o.optDouble("dist", 0);
            if(o.has("elapsed")){ voiceElapsed = o.optInt("elapsed", 0); try{ if(instance!=null && o.optBoolean("running", false) && !instance.svcPaused && voiceElapsed>=0){ if(voiceElapsed < instance.lastSyncedElapsed){ instance.lastSyncedElapsed = voiceElapsed; } else if(voiceElapsed > instance.lastSyncedElapsed){ long wantStart = System.currentTimeMillis() - (long)voiceElapsed*1000L; if(instance.lastSyncedElapsed < 0 || Math.abs(wantStart - instance.svcStartMs) > 2000L){ instance.svcStartMs = wantStart; if(instance.nextVoiceAtMs <= 0) instance.nextVoiceAtMs = instance.svcStartMs + (long)voiceEverySec*1000L; } instance.lastSyncedElapsed = voiceElapsed; } } }catch(Exception ignored){} }
            if(instance!=null){ instance.applyVoiceSettings(); try{ if(instance.voiceHandler==null) instance.startVoiceLoop(); }catch(Exception ignored){} }
        }catch(Exception ignored){}
    }
    @Override public void onCreate() { super.onCreate(); locationManager = (LocationManager) getSystemService(LOCATION_SERVICE); initTts();
        try{ sensorManager = (android.hardware.SensorManager) getSystemService(SENSOR_SERVICE);
            if(sensorManager!=null){ pressureSensor = sensorManager.getDefaultSensor(android.hardware.Sensor.TYPE_PRESSURE);
                if(pressureSensor!=null){ pressureListener = new android.hardware.SensorEventListener(){
                    public void onSensorChanged(android.hardware.SensorEvent e){ try{ if(e.values!=null && e.values.length>0) svcBaroAlt = (double) android.hardware.SensorManager.getAltitude(android.hardware.SensorManager.PRESSURE_STANDARD_ATMOSPHERE, e.values[0]); }catch(Exception ignored){} }
                    public void onAccuracyChanged(android.hardware.Sensor s, int acc){}
                }; sensorManager.registerListener(pressureListener, pressureSensor, android.hardware.SensorManager.SENSOR_DELAY_NORMAL); }
            }
        }catch(Exception ignored){} }
    private void initTts(){
        try{ tts = new TextToSpeech(this, s -> { if(s==TextToSpeech.SUCCESS) applyVoiceSettings(); }); }catch(Exception ignored){}
    }
    private void applyVoiceSettings(){
        try{
            if(tts==null) return;
            tts.setLanguage(new Locale("pt","BR"));
            if("masculina".equals(voiceGender)){ tts.setPitch(0.60f); tts.setSpeechRate(0.95f); } else { tts.setPitch(1.0f); tts.setSpeechRate(1.0f); }
            try{
                java.util.Set<android.speech.tts.Voice> voices = tts.getVoices();
                if(voices!=null){
                    android.speech.tts.Voice best=null;
                    for(android.speech.tts.Voice v: voices){
                        String loc=v.getLocale().toString().toLowerCase(Locale.ROOT);
                        String n=v.getName().toLowerCase(Locale.ROOT);
                        if(loc.startsWith("pt_pt")||n.contains("portugal")) continue;
                        boolean isBR=loc.equals("pt_br")||n.contains("brasil")||n.contains("brazil");
                        if(!isBR) continue;
                        boolean female=n.contains("femin")||n.contains("female")||n.contains("luciana")||n.contains("camila");
                        boolean male=n.contains("masc")||n.contains("male")||n.contains("daniel");
                        if("masculina".equals(voiceGender) && male){ best=v; break; }
                        if("feminina".equals(voiceGender) && female){ best=v; break; }
                    }
                    if(best!=null) tts.setVoice(best);
                }
            }catch(Exception ignored){}
        }catch(Exception ignored){}
    }
    private String pickSvcPhrase(){
        String[] arr = "zoacao".equals(voiceMode) ? ZOACAO : MOTIVA;
        java.util.ArrayList<Integer> bag = "zoacao".equals(voiceMode) ? zoacaoBag : motivaBag;
        if(bag.isEmpty()){ for(int i=0;i<arr.length;i++) bag.add(i); java.util.Collections.shuffle(bag); }
        int idx = bag.remove(bag.size()-1);
        String p = arr[idx];
        if(p.equals(lastSvcPhrase) && !bag.isEmpty()){ int idx2 = bag.remove(bag.size()-1); bag.add(idx); idx = idx2; p = arr[idx]; }
        lastSvcPhrase = p;
        return p;
    }
    private void speakSvc(String txt){
        try{ if(tts!=null && txt!=null) tts.speak(txt, TextToSpeech.QUEUE_FLUSH, null, "sr-svc"); }catch(Exception ignored){}
    }
    private void startVoiceLoop(){
        if(voiceHandler!=null) return;
        voiceHandler = new Handler(Looper.getMainLooper());
        Runnable r = new Runnable(){
            @Override public void run(){
                try{
                    // Relógio próprio: não depende do JS (que pausa quando bloqueia)
                    if(running && !svcPaused && voiceRunning && !voiceOff){
                        long now = System.currentTimeMillis();
                        int elapsedSec = (int)((now - svcStartMs)/1000);
                        // Converte voiceEvery: JS manda "every" em segundos ou "km1/min1" via setVoiceConfig? Usa everySec
                        int everySec = voiceEverySec;
                        // Se o JS mandou string tipo "min1" ou "km1", setVoiceConfig já converteu? Garante mínimo
                        if(!voiceOff && everySec<30) everySec=30;
                        int curMin = elapsedSec/60;
                        int curKm = (int)Math.floor(svcDistKm);
boolean byTime = false;
                        if(voiceEveryKm<=0 && everySec>=30){
                            if(nextVoiceAtMs<=0) nextVoiceAtMs = svcStartMs + (long)everySec*1000L;
                            if(now >= nextVoiceAtMs) byTime = true;
                        }
                        boolean byKm = false; if(voiceEveryKm>0){ byKm = (curKm>0 && (curKm % voiceEveryKm)==0 && curKm!=svcLastAnnouncedKm); }
                        if(byTime || byKm){
                            if(byTime){ if(nextVoiceAtMs <= now) nextVoiceAtMs += (long)everySec*1000L; if(nextVoiceAtMs <= now) nextVoiceAtMs = now + (long)everySec*1000L; }
                            svcLastAnnouncedMin = curMin;
                            svcLastAnnouncedKm = curKm; lastAnnouncedElapsed = elapsedSec;
                            int min = elapsedSec/60;
                            int sec = elapsedSec%60;
                            String msg;
                            String frase = "";
                            if(voicePhrase!=null && !voicePhrase.isEmpty() && !voicePhraseUsed){ frase = voicePhrase; voicePhraseUsed = true; }
                            else frase = pickSvcPhrase();
                            if("zoacao".equals(voiceMode)) msg = "Já são " + String.format(Locale.US, "%.1f", svcDistKm).replace(".",",") + " quilômetros em " + min + " minutos. " + frase;
                            else msg = "Você já percorreu " + String.format(Locale.US, "%.1f", svcDistKm).replace(".",",") + " quilômetros em " + min + " minutos e " + sec + " segundos. " + frase;
                            speakSvc(msg);
                        }
                        if(svcLastAnnouncedKm<0) svcLastAnnouncedKm = curKm;
                        if(svcLastAnnouncedMin<0) svcLastAnnouncedMin = curMin;
                    }
                }catch(Exception ignored){}
                try{ if(running && !notifHidden) updateNotification("Speed Run", buildLiveText()); }catch(Exception ignored){} /* notificacao ticka a cada 1s pelo proprio servico: nao depende do JS (que congela) nem de fix de GPS (parado/sem sinal) */
                if(voiceHandler!=null) voiceHandler.postDelayed(this, 1000);
            }
        };
        voiceHandler.postDelayed(r, 1000);
    }
    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if(intent!=null){
            String a=intent.getAction();
            if(ACTION_STOP.equals(a)){ stopGps(); stopSelf(); return START_NOT_STICKY; }
            if(ACTION_PAUSE.equals(a)){ svcPaused = !svcPaused; if(svcPaused) svcPausedMs = System.currentTimeMillis(); else if(svcPausedMs>0){ svcStartMs += (System.currentTimeMillis()-svcPausedMs); svcPausedMs=0; } callJs("__onNotifAction('pause')"); return START_STICKY; }
            if(ACTION_CLOSE.equals(a)){ notifHidden=true; try{ android.app.NotificationManager nm2=(android.app.NotificationManager) getSystemService(NOTIFICATION_SERVICE); if(nm2!=null) nm2.cancel(NOTIF_ID); }catch(Exception ignored){} try{ stopForeground(true); }catch(Exception ignored){} callJs("__onNotifAction('close')"); return START_STICKY; }
            if(ACTION_FINISH.equals(a)){ callJs("__onNotifAction('finish')"); return START_STICKY; }
            if(ACTION_OPEN.equals(a)){ try{ Intent open=new Intent(this, MainActivity.class); open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_REORDER_TO_FRONT|Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP); startActivity(open); }catch(Exception ignored){} return START_STICKY; }
        }
        if(running) stopGps();
        startGps();
        return START_STICKY;
    }
    private void callJs(String js){
        try{ if(bridge!=null && bridge.getWebView()!=null) bridge.getWebView().post(() -> bridge.getWebView().evaluateJavascript(js, null)); }catch(Exception ignored){}
    }
    private void startGps() {
        if(running) return;
        running = true; instance = this; notifHidden=false; lastAnnouncedElapsed=0; nextVoiceAtMs=0; lastSyncedElapsed=-1; svcStartMs = System.currentTimeMillis(); svcPaused=false; svcPausedMs=0; svcDistKm=0; svcLastLoc=null; svcLastAnnouncedKm=-1; svcLastAnnouncedMin=-1;
        lastAnnouncedElapsed = 0; lastAnnouncedKm = -1;
        createChannel();
        startForeground(NOTIF_ID, buildNotification("Speed Run", buildLiveText()));
        startVoiceLoop();
        listener = new LocationListener() {
            @Override public void onLocationChanged(Location loc) { deliver(loc); }
            @Override public void onStatusChanged(String p, int s, Bundle e) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {}
        };
        try {
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1f, listener, Looper.getMainLooper());
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 1000, 1f, listener, Looper.getMainLooper());
        } catch (SecurityException e) {}
    }
    private void deliver(Location loc) {
        try { try{ if(svcBaroAlt!=null) loc.setAltitude(svcBaroAlt); }catch(Exception ignored){} /* barometro > GPS p/ altitude */
            // Distância própria do serviço (não depende do JS)
            if(svcLastLoc!=null && !svcPaused){
                float[] res = new float[1];
                Location.distanceBetween(svcLastLoc.getLatitude(), svcLastLoc.getLongitude(), loc.getLatitude(), loc.getLongitude(), res);
                double dKm = res[0]/1000.0;
                // Filtro: ignora salto impossível (>45 km/h para corrida, >90 para pedal)
                double dtH = Math.max(1, (System.currentTimeMillis()-svcLastLoc.getTime())/1000.0)/3600.0;
                double spd = dKm/Math.max(0.0001, dtH);
                if(spd<=90) svcDistKm += dKm;
            }
            svcLastLoc = loc;
            JSONObject p = new JSONObject();
            p.put("lat", loc.getLatitude()); p.put("lng", loc.getLongitude());
            p.put("acc", loc.hasAccuracy() ? loc.getAccuracy() : 999);
            p.put("alt", loc.hasAltitude() ? Math.round(loc.getAltitude()) : JSONObject.NULL);
            p.put("speed", loc.hasSpeed() ? loc.getSpeed() * 3.6 : JSONObject.NULL);
            p.put("t", System.currentTimeMillis());
            String js = "window.__nativeGps && window.__nativeGps(" + p.toString() + ")";
            callJs(js);
            if(!notifHidden) updateNotification("Speed Run", buildLiveText());
        } catch (Exception ignored) {}
    }
    private void stopGps() {
        running = false;
        try { if (locationManager != null && listener != null) locationManager.removeUpdates(listener); } catch (Exception ignored) {}
        try { stopForeground(true); } catch (Exception ignored) {}
        try { if (tts!=null) { tts.stop(); } } catch (Exception ignored) {}
    }
    @Override public void onDestroy() { try{ if(sensorManager!=null && pressureListener!=null) sensorManager.unregisterListener(pressureListener); }catch(Exception ignored){} stopGps(); super.onDestroy(); }
    @Override public IBinder onBind(Intent intent) { return null; }
    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Speed Run GPS", NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.createNotificationChannel(ch);
        }
    }
    private PendingIntent svcIntent(String action){
        Intent i = new Intent(this, GpsForegroundService.class); i.setAction(action);
        return PendingIntent.getService(this, action.hashCode(), i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private android.graphics.Bitmap getLargeIcon(){ try{ int id=getResources().getIdentifier("ic_notif_large","drawable",getPackageName()); if(id==0) id=getResources().getIdentifier("ic_notif_large","mipmap",getPackageName()); if(id!=0) return android.graphics.BitmapFactory.decodeResource(getResources(), id); }catch(Exception ignored){} return null; }
    private int getIconRes(){ try{ int id = getResources().getIdentifier("ic_stat_run","drawable",getPackageName()); if(id==0) id = getResources().getIdentifier("ic_stat_run","mipmap",getPackageName()); if(id!=0) return id; }catch(Exception ignored){} return android.R.drawable.ic_menu_mylocation; }
    private Notification buildNotification(String title, String text) {
        Intent open = new Intent(this, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 100, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent openAction = new Intent(this, MainActivity.class);
        openAction.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(this, 101, openAction, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new NotificationCompat.Builder(this, CHANNEL_ID).setContentTitle(title).setContentText(text).setSmallIcon(getIconRes()).setLargeIcon(getLargeIcon()).setOngoing(true).setContentIntent(pi).setOnlyAlertOnce(true)
            .addAction(android.R.drawable.ic_media_pause, "Pausar", svcIntent(ACTION_PAUSE))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Fechar", svcIntent(ACTION_CLOSE))
            .addAction(android.R.drawable.ic_menu_view, "Abrir", openPi)
            .build();
    }
    private String buildLiveText(){
        try{
            String icon = "\uD83C\uDFC3";
            if("Pedalada".equals(svcSport)||"Ciclismo".equals(svcSport)) icon = "\uD83D\uDEB4";
            else if("Caminhada".equals(svcSport)) icon = "\uD83D\uDEB6";
            long elMs = 0;
            if(svcStartMs>0){
                elMs = System.currentTimeMillis()-svcStartMs;
                if(svcPaused && svcPausedMs>0) elMs -= (System.currentTimeMillis()-svcPausedMs);
            }
            long s = Math.max(0, elMs/1000);
            String mm = String.format(Locale.ROOT, "%02d:%02d", s/60, s%60);
            return icon+" "+svcSport+" \u2022 "+mm+" \u2022 "+String.format(Locale.ROOT, "%.2f", svcDistKm)+" km";
        }catch(Exception e){ return lastNotif; }
    }
    private void updateNotification(String title, String text) {
        try {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) nm.notify(NOTIF_ID, buildNotification(title, text));
        } catch (Exception ignored) {}
    }
}

package com.cadence.app.auth;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Twilio REST adapter. It fails closed when production SMS credentials are absent. */
@Service
public class SmsDeliveryService {
    private final String accountSid, authToken, from;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    public SmsDeliveryService(@Value("${app.sms.twilio-account-sid:}") String accountSid,
        @Value("${app.sms.twilio-auth-token:}") String authToken,
        @Value("${app.sms.twilio-from:}") String from) {
        this.accountSid=accountSid; this.authToken=authToken; this.from=from;
    }
    public boolean isConfigured(){return !accountSid.isBlank()&&!authToken.isBlank()&&!from.isBlank();}
    public void send(String to,String body){
        if(!isConfigured()) throw new IllegalStateException("Mobile recovery is not configured. Set Twilio SMS credentials before enabling this channel.");
        if(!accountSid.matches("AC[0-9a-fA-F]{32}") || !from.matches("\\+[1-9][0-9]{7,14}")) throw new IllegalStateException("Twilio Account SID or sender number is invalid.");
        if(to==null||!to.matches("\\+[1-9][0-9]{7,14}")) throw new IllegalArgumentException("Use a valid E.164 mobile number.");
        try {
            String form="To="+enc(to)+"&From="+enc(from)+"&Body="+enc(body);
            String auth=Base64.getEncoder().encodeToString((accountSid+":"+authToken).getBytes(StandardCharsets.UTF_8));
            HttpRequest request=HttpRequest.newBuilder(URI.create("https://api.twilio.com/2010-04-01/Accounts/"+accountSid+"/Messages.json"))
                .timeout(Duration.ofSeconds(10)).header("Authorization","Basic "+auth)
                .header("Content-Type","application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(form)).build();
            HttpResponse<Void> response=client.send(request,HttpResponse.BodyHandlers.discarding());
            if(response.statusCode()<200||response.statusCode()>=300) throw new IllegalStateException("SMS provider rejected the delivery request (HTTP "+response.statusCode()+").");
        } catch(InterruptedException e){Thread.currentThread().interrupt();throw new IllegalStateException("SMS delivery was interrupted.",e);}
          catch(java.io.IOException e){throw new IllegalStateException("SMS delivery failed.",e);}
    }
    private static String enc(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8);}
}

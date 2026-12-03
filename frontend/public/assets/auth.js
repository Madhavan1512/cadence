import { api, csrf, safeText } from './api.js';
import { loginWithPasskeyFlow, isPasskeySupported } from './webauthn.js';
const $ = (s, root=document)=>root.querySelector(s);
const notice=(form,msg,kind='error')=>{const el=$('.form-notice',form);if(el){el.textContent=msg;el.dataset.kind=kind;}};
const login=$('#login-form'),mfaLogin=$('#mfa-login-form');
let pendingMfaChallenge='';
function openWorkspace(user){notice(login,'Signed in. Opening your workspace…','success');const page=user.role==='ADMIN'?'/admin.html':user.role==='SUPPORT'?'/support.html':'/app.html';location.assign(page);}
if(login) login.addEventListener('submit',async e=>{
 e.preventDefault();const form=e.currentTarget;const data=Object.fromEntries(new FormData(form));
 try{await csrf();const user=await api('/api/auth/login',{method:'POST',body:JSON.stringify({email:data.email,password:data.password})});
  if(user.mfaRequired){pendingMfaChallenge=user.challengeToken;form.hidden=true;mfaLogin.hidden=false;mfaLogin.querySelector('[name="code"]').focus();return;}
  if(user.mfaSetupRequired){location.assign('/mfa-setup.html');return;}
  openWorkspace(user);
 }catch(err){notice(form, err.status===401 ? 'Login failed. Verify your email first. For local testing, open the Mailpit inbox at http://localhost:8025 and use the verification message. If already verified, check that the email and password are correct.' : err.message);}
});
if(mfaLogin)mfaLogin.addEventListener('submit',async e=>{
 e.preventDefault();const form=e.currentTarget,code=String(new FormData(form).get('code')||'').trim();
 try{const user=await api('/api/auth/login/mfa',{method:'POST',body:JSON.stringify({challengeToken:pendingMfaChallenge,code})});pendingMfaChallenge='';openWorkspace(user);}
 catch(err){notice(form,err.message);}
});
$('#mfa-backup-verify')?.addEventListener('click',async()=>{const f=mfaLogin,code=$('#mfa-backup-code').value.trim().toUpperCase();try{const user=await api('/api/auth/login/mfa/recovery/backup',{method:'POST',body:JSON.stringify({challengeToken:pendingMfaChallenge,code})});pendingMfaChallenge='';openWorkspace(user);}catch(e){notice(f,e.message);}});
$('#mfa-email-recovery-start')?.addEventListener('click',async()=>{const f=mfaLogin;try{const r=await api('/api/auth/login/mfa/recovery/email/start',{method:'POST',body:JSON.stringify({challengeToken:pendingMfaChallenge})});notice(f,r.message,'success');$('#mfa-email-recovery-code-label').hidden=false;$('#mfa-email-recovery-verify').hidden=false;$('#mfa-email-recovery-verify').dataset.channel='email';$('#mfa-email-recovery-code').focus();}catch(e){notice(f,e.message);}});
$('#mfa-mobile-recovery-start')?.addEventListener('click',async()=>{const f=mfaLogin;try{const r=await api('/api/auth/login/mfa/recovery/mobile/start',{method:'POST',body:JSON.stringify({challengeToken:pendingMfaChallenge})});notice(f,r.message,'success');$('#mfa-email-recovery-code-label').hidden=false;$('#mfa-email-recovery-verify').hidden=false;$('#mfa-email-recovery-code').focus();$('#mfa-email-recovery-verify').dataset.channel='mobile';}catch(e){notice(f,e.message);}});
$('#mfa-email-recovery-verify')?.addEventListener('click',async()=>{const b=$('#mfa-email-recovery-verify'),channel=b.dataset.channel||'email',f=mfaLogin,code=$('#mfa-email-recovery-code').value.trim();try{const user=await api(`/api/auth/login/mfa/recovery/${channel}/verify`,{method:'POST',body:JSON.stringify({challengeToken:pendingMfaChallenge,code})});pendingMfaChallenge='';if(user.mfaSetupRequired){location.assign('/mfa-setup.html');return;}openWorkspace(user);}catch(e){notice(f,e.message);}});
$('#mfa-back')?.addEventListener('click',()=>{pendingMfaChallenge='';mfaLogin.hidden=true;login.hidden=false;mfaLogin.reset();});
const passkeyBtn=$('#passkey-login');
if(passkeyBtn){
 if(!isPasskeySupported())passkeyBtn.hidden=true;
 passkeyBtn.addEventListener('click',async()=>{
  const email=login?.querySelector('[name="email"]')?.value||'';
  try{const user=await loginWithPasskeyFlow(email);if(user.mfaSetupRequired){location.assign('/mfa-setup.html');return;}openWorkspace(user);}
  catch(err){notice(login,err.message);}
 });
}
const register=$('#register-form');
if(register) register.addEventListener('submit',async e=>{
 e.preventDefault();const form=e.currentTarget;const data=Object.fromEntries(new FormData(form));
 try{await csrf();const res=await api('/api/auth/register',{method:'POST',body:JSON.stringify({name:data.name,email:data.email,password:data.password,plan:data.plan,termsAccepted:form.querySelector('[name="termsAccepted"]').checked})});
  notice(form,res.message,'success');form.reset();
 }catch(err){notice(form,err.message);}
});
const forgot=$('#forgot-form');
if(forgot)forgot.addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget;try{await api('/api/auth/forgot-password',{method:'POST',body:JSON.stringify({email:new FormData(f).get('email')})});notice(f,'If an account matches this address, a reset link will be sent.','success');}catch(err){notice(f,err.message);}});
const reset=$('#reset-form');
if(reset)reset.addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget;const data=Object.fromEntries(new FormData(f));try{const token=new URLSearchParams(location.search).get('token');await api('/api/auth/reset-password',{method:'POST',body:JSON.stringify({token,password:data.password})});notice(f,'Password changed. You can now log in.','success');}catch(err){notice(f,err.message);}});
const verify=$('#verify-message'),verifyButton=$('#verify-button');
if(verify && verifyButton){const token=new URLSearchParams(location.search).get('token');if(!token){verify.textContent='Verification link is missing.';verifyButton.disabled=true;}else verifyButton.addEventListener('click',async()=>{verifyButton.disabled=true;try{await csrf();const result=await api('/api/auth/verify-email',{method:'POST',body:JSON.stringify({token})});verify.textContent=result.message;}catch(e){verify.textContent=e.message;verifyButton.disabled=false;}});} 
const forgotLink=$('[data-forgot-link]');
if(forgotLink)forgotLink.addEventListener('click',e=>{e.preventDefault();location.href='/forgot-password.html';});

const resend=$('#resend-verification-form');
if(resend)resend.addEventListener('submit',async e=>{e.preventDefault();const form=e.currentTarget;try{await api('/api/auth/resend-verification',{method:'POST',body:JSON.stringify({email:new FormData(form).get('email')})});notice(form,'If an unverified account matches that address, a verification link will be sent.','success');}catch(err){notice(form,err.message);}});

const deviceReset=$('#device-reset-form');
if(deviceReset)deviceReset.addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget,d=Object.fromEntries(new FormData(f));try{await csrf();const result=await api('/api/auth/device-reset',{method:'POST',body:JSON.stringify({email:d.email,password:d.password})});notice(f,result.message,'success');}catch(err){notice(f,err.message);}});

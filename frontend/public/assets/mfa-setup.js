import { api, csrf } from './api.js';
const $=s=>document.querySelector(s);
let role='ADMIN';
async function boot(){
 try{await csrf();const me=await api('/api/auth/me');role=me.role;if(!['ADMIN','SUPPORT'].includes(role)){location.assign('/app.html');return;}if(me.mfaEnabled){$('#security-page-title').textContent='Manage account recovery';$('#mfa-setup-start').hidden=true;$('#mfa-setup-confirm').hidden=true;$('#mfa-backup-management').hidden=false;}}
 catch(e){location.assign('/login.html');}
}
$('#mfa-phone-form')?.addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget,d=Object.fromEntries(new FormData(f));try{const r=await api('/api/auth/mfa/phone/start',{method:'POST',body:JSON.stringify({phone:d.phone,password:d.password})});f.querySelector('.form-notice').textContent=r.message;$('#mfa-phone-confirm').hidden=false;}catch(err){f.querySelector('.form-notice').textContent=err.message;}});
$('#mfa-phone-confirm')?.addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget,code=new FormData(f).get('code');try{const r=await api('/api/auth/mfa/phone/confirm',{method:'POST',body:JSON.stringify({code})});f.querySelector('.form-notice').textContent=r.message;}catch(err){f.querySelector('.form-notice').textContent=err.message;}});
$('#mfa-start')?.addEventListener('click',async()=>{const button=$('#mfa-start'),notice=$('#mfa-setup-start .form-notice');button.disabled=true;try{const password=$('#mfa-password').value;const result=await api('/api/auth/mfa/setup',{method:'POST',body:JSON.stringify({password})});$('#mfa-secret').textContent=result.secret;$('#mfa-uri').textContent=result.otpauthUri;$('#mfa-setup-confirm').hidden=false;$('#mfa-setup-start').hidden=true;}catch(e){notice.textContent=e.message;button.disabled=false;}});
$('#mfa-copy')?.addEventListener('click',async()=>{try{await navigator.clipboard.writeText($('#mfa-secret').textContent);$('#mfa-copy').textContent='Copied';}catch(e){$('#mfa-copy').textContent='Select key to copy';}});
$('#mfa-confirm-form')?.addEventListener('submit',async e=>{e.preventDefault();const form=e.currentTarget,code=new FormData(form).get('code');try{const result=await api('/api/auth/mfa/confirm',{method:'POST',body:JSON.stringify({code})});form.querySelector('.form-notice').textContent=result.message;$('#mfa-backup-management').hidden=false;$('#mfa-setup-confirm').hidden=true;}catch(err){form.querySelector('.form-notice').textContent=err.message;}});
boot();

$('#mfa-backup-form')?.addEventListener('submit',async e=>{e.preventDefault();const f=e.currentTarget,d=Object.fromEntries(new FormData(f));try{const r=await api('/api/auth/mfa/backup-codes',{method:'POST',body:JSON.stringify(d)});$('#mfa-backup-codes').textContent=r.codes.join('\n');$('#mfa-backup-codes').hidden=false;f.querySelector('.form-notice').textContent=r.message;f.reset();}catch(err){f.querySelector('.form-notice').textContent=err.message;}});

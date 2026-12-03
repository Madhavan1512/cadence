import { api, csrf, safeText } from './api.js';
const statusNode = document.querySelector('#student-status');
const providerNode = document.querySelector('#provider-status');
const startForm = document.querySelector('#student-start-form');
try {
  const result = await api('/api/student-verification/status');
  statusNode.textContent = result.eligible
    ? 'Your student eligibility is verified and currently valid.'
    : (result.message || 'Student pricing is not available yet. Your account has not been granted student pricing.');
  const providers = result.providerSetup || {};
  providerNode.innerHTML = [
    `SheerID: ${providers.sheerid?.ready ? 'available' : 'not connected'}`,
    `DigiLocker/NAD: ${providers.digilockerNad?.ready ? 'available' : 'not connected'}`
  ].map(safeText).join(' · ');
  if (startForm && providers.sheerid?.ready && !result.eligible) {
    startForm.hidden = false;
    startForm.addEventListener('submit', async e => {
      e.preventDefault();
      const notice = startForm.querySelector('.form-notice');
      const data = Object.fromEntries(new FormData(startForm));
      try {
        await csrf();
        const res = await api('/api/student-verification/sheerid/start', {
          method: 'POST',
          body: JSON.stringify({
            consentAccepted: Boolean(startForm.querySelector('[name="consentAccepted"]')?.checked),
            countryCode: data.countryCode,
            institutionName: data.institutionName
          })
        });
        if (res.redirectUrl) location.assign(res.redirectUrl);
      } catch (err) {
        if (notice) notice.textContent = err.message;
      }
    });
  }
} catch (error) {
  statusNode.textContent = error.status === 401
    ? 'Please sign in to check student eligibility.'
    : 'We could not load your verification status. Please try again later.';
  providerNode.textContent = '';
}

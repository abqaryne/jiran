import {importPKCS8, SignJWT} from 'jose';
import chores from './chore-reminders.js';

// Dedicated scheduled Worker. No public handler or credentials in Android.
async function accessToken(env) {
  const endpoint = 'https://oauth2.googleapis.com/token';
  const key = await importPKCS8(env.GOOGLE_PRIVATE_KEY, 'RS256');
  const scope = 'https://www.googleapis.com/auth/datastore https://www.googleapis.com/auth/firebase.messaging';
  const assertion = await new SignJWT({scope}).setProtectedHeader({alg: 'RS256'})
    .setIssuer(env.GOOGLE_CLIENT_EMAIL).setAudience(endpoint).setIssuedAt().setExpirationTime('10m').sign(key);
  const response = await fetch(endpoint, {method: 'POST', redirect: 'error',
    body: new URLSearchParams({grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion})});
  if (!response.ok) throw new Error('Reminder authentication failed');
  return (await response.json()).access_token;
}

export default {
  async scheduled(event, env) {
    if (env.MODE !== 'production' || env.FIREBASE_PROJECT_ID !== 'jiran-mad') {
      throw new Error('Scheduled reminders require reviewed production configuration');
    }
    const token = await accessToken(env);
    const stats = await chores.runReminders({project: env.FIREBASE_PROJECT_ID, token,
      now: new Date(event.scheduledTime)});
    console.log('Chore reminders', stats);
  },
};

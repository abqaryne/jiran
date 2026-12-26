import houseRules from './house-rules.js';
import householdApiModule from './household-api.js';
import chatPhotos from './chat-photos.js';
import commute from './commute.js';
import connections from './connections.js';
import contracts from './contracts.js';
import groups from './groups.js';
import listings from './listings.js';
import matches from './matches.js';
import notify from './notify.js';
import publish from './publish.js';
import reminders from './chore-reminders.js';
import scheduled from './scheduled.js';
import search from './search.js';
import sample01 from '../functions/fixtures/contracts/agreement-01.txt';
import sample02 from '../functions/fixtures/contracts/agreement-02.txt';
import sample03 from '../functions/fixtures/contracts/agreement-03.txt';
import sample04 from '../functions/fixtures/contracts/agreement-04.txt';
import sample05 from '../functions/fixtures/contracts/agreement-05.txt';
import sample06 from '../functions/fixtures/contracts/agreement-06.txt';
import sample07 from '../functions/fixtures/contracts/agreement-07.txt';
import sample08 from '../functions/fixtures/contracts/agreement-08.txt';
import sample09 from '../functions/fixtures/contracts/agreement-09.txt';
import sample10 from '../functions/fixtures/contracts/agreement-10.txt';

const chatPhotoApi = chatPhotos.createChatPhotoWorker();
const commuteApi = commute.createCommuteWorker();
const connectionApi = connections.createConnectionWorker();
const contractApi = contracts.createContractWorker({sampleTexts: [sample01, sample02, sample03, sample04, sample05,
  sample06, sample07, sample08, sample09, sample10]});
const householdApi = householdApiModule.createHouseholdApi();
const groupApi = groups.createGroupWorker();
const listingApi = listings.createListingWorker();
const matchApi = matches.createMatchWorker();
const notifyApi = notify.createNotifyWorker();
const publishApi = publish.createPublishWorker();
const runChores = reminders.createChoreSchedule();
const cleanup = scheduled.createScheduledCleanup();
const searchApi = search.createSearchWorker();

export default {
  fetch(request, env) {
    const {pathname} = new URL(request.url);
    if (houseRules.RULES_PATH.test(pathname)) return houseRules.handle(request, env);
    if (householdApiModule.matches(pathname)) return householdApi.fetch(request, env);
    if (pathname === search.SEARCH_PATH) return searchApi.fetch(request, env);
    if (pathname === connections.CONNECTIONS_PATH) return connectionApi.fetch(request, env);
    if (pathname === contracts.CONTRACT_PATH) return contractApi.fetch(request, env);
    if (pathname === groups.GROUPS_PATH) return groupApi.fetch(request, env);
    if (pathname === notify.NOTIFY_PATH) return notifyApi.fetch(request, env);
    if (pathname === matches.MATCHES_PATH) return matchApi.fetch(request, env);
    if (chatPhotos.CHAT_PHOTO_PATH.test(pathname)) return chatPhotoApi.fetch(request, env);
    if (publish.PUBLISH_PATH.test(pathname)) return publishApi.fetch(request, env);
    return (pathname.startsWith('/commute') || pathname === '/transit-route' ? commuteApi : listingApi).fetch(request, env);
  },
  async scheduled(controller, env) {
    const now = new Date(controller.scheduledTime);
    if (controller.cron === reminders.CRON) {
      console.log(JSON.stringify(await runChores(env, now)));
    } else {
      console.log(JSON.stringify(await cleanup.run(env, now))); // Counts only.
    }
  },
};

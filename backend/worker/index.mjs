import chatPhotos from './chat-photos.js';
import commute from './commute.js';
import connections from './connections.js';
import listings from './listings.js';
import publish from './publish.js';
import scheduled from './scheduled.js';

const chatPhotoApi = chatPhotos.createChatPhotoWorker();
const commuteApi = commute.createCommuteWorker();
const connectionApi = connections.createConnectionWorker();
const listingApi = listings.createListingWorker();
const publishApi = publish.createPublishWorker();
const cleanup = scheduled.createScheduledCleanup();

export default {
  fetch(request, env) {
    const {pathname} = new URL(request.url);
    if (pathname === connections.CONNECTIONS_PATH) return connectionApi.fetch(request, env);
    if (chatPhotos.CHAT_PHOTO_PATH.test(pathname)) return chatPhotoApi.fetch(request, env);
    if (publish.PUBLISH_PATH.test(pathname)) return publishApi.fetch(request, env);
    return (pathname.startsWith('/commute') || pathname === '/transit-route' ? commuteApi : listingApi).fetch(request, env);
  },
  async scheduled(controller, env) {
    console.log(JSON.stringify(await cleanup.run(env, new Date(controller.scheduledTime)))); // Counts only.
  },
};

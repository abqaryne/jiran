import commute from './commute.js';
import connections from './connections.js';
import listings from './listings.js';

const commuteApi = commute.createCommuteWorker();
const connectionApi = connections.createConnectionWorker();
const listingApi = listings.createListingWorker();

export default {
  fetch(request, env) {
    const {pathname} = new URL(request.url);
    if (pathname === connections.CONNECTIONS_PATH) return connectionApi.fetch(request, env);
    return (pathname.startsWith('/commute') || pathname === '/transit-route' ? commuteApi : listingApi).fetch(request, env);
  },
};

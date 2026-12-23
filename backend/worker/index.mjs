import commute from './commute.js';
import listings from './listings.js';

const commuteApi = commute.createCommuteWorker();
const listingApi = listings.createListingWorker();

export default {
  fetch(request, env) {
    const {pathname} = new URL(request.url);
    return (pathname.startsWith('/commute') || pathname === '/transit-route' ? commuteApi : listingApi).fetch(request, env);
  },
};

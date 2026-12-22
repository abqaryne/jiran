import listings from './listings.js';
import search from './search.js';

const listingWorker = listings.createListingWorker();
const searchWorker = search.createSearchWorker();

export default {
  fetch(request, env) {
    const {pathname} = new URL(request.url);
    return (pathname === search.SEARCH_PATH ? searchWorker : listingWorker).fetch(request, env);
  },
};

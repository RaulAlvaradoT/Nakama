import { handleStreamRequest } from "../../lib/stream.mjs";

export default {
  fetch(request) {
    return handleStreamRequest(request);
  },
};

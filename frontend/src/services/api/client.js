import api from '../api';

export const unwrap = (promise) => promise.then((res) => res.data.data);
export { api };

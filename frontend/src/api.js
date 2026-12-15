import axios from 'axios'

const http = axios.create({
  baseURL: '/api',
  timeout: 120000
})

http.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const message = error.response?.data?.message || error.message || '请求失败'
    return Promise.reject(new Error(message))
  }
)

export const importDocx = (file) => {
  const form = new FormData()
  form.append('file', file)
  return http.post('/docx/import', form)
}

export const fetchWorks = () => http.get('/works')

export const registerWork = (id) => http.post(`/works/${id}/register`)

export const registerAllWorks = () => http.post('/works/register-all')

export const verifyImage = (file) => {
  const form = new FormData()
  form.append('file', file)
  return http.post('/verify', form)
}

export const fetchChainStatus = () => http.get('/chain/status')

# 数字作品区块链确权系统

基于本地以太坊链（Hardhat）的数字作品确权与存证 Demo，包含链上确权合约、Spring Boot 后端与 Vue 3 前端。

## 目录结构

```
code/
├── chain/      Hardhat 链与确权合约（Solidity 0.8.24）
├── backend/    Spring Boot 3 后端（web3j + JPA + 腾讯云 COS）
└── frontend/   Vue 3 + Vite + Element Plus 前端
```

## 功能概览

- 作品登记上链：文件哈希（SHA-256）与感知哈希（图片相似度）双重指纹，链上存证
- 批量导入与 Word 文档解析（`.docx`）
- 作品核验：按文件内容或图片相似度比对链上记录
- 存储支持本地磁盘（`local`）与腾讯云 COS（`cos`）两种模式

## 快速开始

### 1. 启动本地链并部署合约

```bash
cd chain
npm install
npm run node          # 终端 1：启动本地链（127.0.0.1:8545）
npm run deploy        # 终端 2：部署合约，生成 chain/deployed.json
```

### 2. 配置并启动后端

```bash
cd backend
# 复制模板并按需填写数据库等配置
cp src/main/resources/application.example.yml src/main/resources/application-local.yml
mvn spring-boot:run
```

后端默认监听 `8080`，可通过环境变量 `MYSQL_HOST`、`MYSQL_PORT`、`MYSQL_DATABASE`、`MYSQL_USERNAME`、`MYSQL_PASSWORD`、`STORAGE_TYPE`、`COS_SECRET_ID`、`COS_SECRET_KEY`、`COS_BUCKET`、`COS_REGION` 覆盖配置。

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev           # http://localhost:5173
```

## 说明

- 数据库凭据、COS 密钥等敏感配置不纳入版本管理，请通过 `application-local.yml` 或环境变量注入。
- `chain/deployed.json` 为本地链部署记录，重启节点后需重新部署。

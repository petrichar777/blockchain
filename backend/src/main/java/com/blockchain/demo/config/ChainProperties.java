package com.blockchain.demo.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "chain")
public class ChainProperties {

    private String rpcUrl = "http://127.0.0.1:8545";
    private String fromAddress = "0xf39Fd6e51aad88F6F4ce6aB8827279cffFb92266";
    private String contractAddress = "";
    private long gasLimit = 300_000L;
    private String deployedFile = "../chain/deployed.json";

    public String getRpcUrl() {
        return rpcUrl;
    }

    public void setRpcUrl(String rpcUrl) {
        this.rpcUrl = rpcUrl;
    }

    public String getFromAddress() {
        return fromAddress;
    }

    public void setFromAddress(String fromAddress) {
        this.fromAddress = fromAddress;
    }

    public String getContractAddress() {
        return contractAddress;
    }

    public void setContractAddress(String contractAddress) {
        this.contractAddress = contractAddress;
    }

    public long getGasLimit() {
        return gasLimit;
    }

    public void setGasLimit(long gasLimit) {
        this.gasLimit = gasLimit;
    }

    public String getDeployedFile() {
        return deployedFile;
    }

    public void setDeployedFile(String deployedFile) {
        this.deployedFile = deployedFile;
    }
}

const fs = require("fs");
const path = require("path");

async function main() {
  const factory = await ethers.getContractFactory("WorkRegistry");
  const contract = await factory.deploy();
  await contract.waitForDeployment();

  const address = await contract.getAddress();
  const network = await ethers.provider.getNetwork();
  const payload = {
    address,
    chainId: network.chainId.toString(),
    deployedAt: new Date().toISOString()
  };

  const outFile = path.join(__dirname, "..", "deployed.json");
  fs.writeFileSync(outFile, JSON.stringify(payload, null, 2), "utf8");
  console.log(`WorkRegistry deployed: ${address}`);
  console.log(`deployed.json written: ${outFile}`);
}

main().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});

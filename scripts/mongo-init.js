// Creates a least-privilege application user scoped strictly to the ARAM log database
// when MONGO_APP_USER and MONGO_APP_PASSWORD are provided at container initialization.
const appUser = process.env.MONGO_APP_USER;
const appPassword = process.env.MONGO_APP_PASSWORD;
const targetDbName = process.env.MONGO_INITDB_DATABASE || 'aram_ai_logs';

if (appUser && appPassword) {
  const targetDb = db.getSiblingDB(targetDbName);
  const existing = targetDb.getUser(appUser);
  if (!existing) {
    targetDb.createUser({
      user: appUser,
      pwd: appPassword,
      roles: [{ role: 'readWrite', db: targetDbName }],
    });
    print(`Created least-privilege MongoDB user '${appUser}' on database '${targetDbName}'.`);
  }
}

targetScope = 'resourceGroup'

param prefix string
param location string = resourceGroup().location
param environmentId string
param identityId string
param vaultUri string
param registryServer string
param databaseHost string
param imageTag string
param adminEmail string = 'admin@cloudshop.local'
param expiresAt string
@allowed(['migration', 'service'])
param phase string

var secrets = [
  { name: 'db-app', keyVaultUrl: '${vaultUri}secrets/mysql-app-password', identity: identityId }
  { name: 'db-admin', keyVaultUrl: '${vaultUri}secrets/mysql-migration-password', identity: identityId }
  { name: 'admin', keyVaultUrl: '${vaultUri}secrets/shop-admin-password', identity: identityId }
]
var image = '${registryServer}/cloudshop:${imageTag}'
var jdbc = 'jdbc:mysql://${databaseHost}:3306/cloudshop_demo?sslMode=VERIFY_IDENTITY&serverTimezone=America/Lima&connectTimeout=10000&socketTimeout=30000'
var commonEnv = [
  { name: 'SPRING_PROFILES_ACTIVE', value: 'azure-ha' }
  { name: 'DB_URL', value: jdbc }
  { name: 'JAVA_TOOL_OPTIONS', value: '-Duser.timezone=America/Lima -XX:MaxRAMPercentage=60 -XX:MaxMetaspaceSize=192m' }
]

resource migration 'Microsoft.App/jobs@2024-03-01' = if (phase == 'migration') {
  name: '${prefix}-migrate'
  location: location
  tags: { project: 'cloudshop', purpose: 'academic-ha-demo', expiresAt: expiresAt }
  identity: { type: 'UserAssigned', userAssignedIdentities: { '${identityId}': {} } }
  properties: {
    environmentId: environmentId
    configuration: {
      triggerType: 'Manual'
      replicaTimeout: 600
      replicaRetryLimit: 1
      manualTriggerConfig: { parallelism: 1, replicaCompletionCount: 1 }
      registries: [{ server: registryServer, identity: identityId }]
      secrets: secrets
    }
    template: {
      containers: [{
        name: 'migrate'
        image: image
        resources: { cpu: json('0.5'), memory: '1Gi' }
        env: concat(commonEnv, [
          { name: 'DB_USERNAME', value: 'cloudshop_migrator' }
          { name: 'DB_PASSWORD', secretRef: 'db-admin' }
          { name: 'APP_DB_PASSWORD', secretRef: 'db-app' }
          { name: 'DB_NAME', value: 'cloudshop_demo' }
          { name: 'FLYWAY_ENABLED', value: 'true' }
          { name: 'APP_MIGRATION_ONLY', value: 'true' }
          { name: 'SPRING_MAIN_WEB_APPLICATION_TYPE', value: 'none' }
        ])
      }]
    }
  }
}
resource app 'Microsoft.App/containerApps@2024-03-01' = if (phase == 'service') {
  name: '${prefix}-shop'
  location: location
  tags: { project: 'cloudshop', purpose: 'academic-ha-demo', expiresAt: expiresAt }
  identity: { type: 'UserAssigned', userAssignedIdentities: { '${identityId}': {} } }
  properties: {
    managedEnvironmentId: environmentId
    configuration: {
      activeRevisionsMode: 'Single'
      registries: [{ server: registryServer, identity: identityId }]
      secrets: [secrets[0], secrets[2]]
      ingress: { external: true, targetPort: 8080, transport: 'auto', allowInsecure: false, stickySessions: { affinity: 'none' } }
    }
    template: {
      revisionSuffix: imageTag
      containers: [{
        name: 'shop'
        image: image
        resources: { cpu: json('0.5'), memory: '1Gi' }
        env: concat(commonEnv, [
          { name: 'DB_USERNAME', value: 'cloudshop_app' }
          { name: 'DB_PASSWORD', secretRef: 'db-app' }
          { name: 'FLYWAY_ENABLED', value: 'false' }
          { name: 'ADMIN_EMAIL', value: adminEmail }
          { name: 'ADMIN_PASSWORD', secretRef: 'admin' }
        ])
        probes: [
          { type: 'Startup', httpGet: { path: '/actuator/health/liveness', port: 8080 }, periodSeconds: 5, timeoutSeconds: 3, failureThreshold: 60 }
          { type: 'Liveness', httpGet: { path: '/actuator/health/liveness', port: 8080 }, periodSeconds: 15, timeoutSeconds: 3, failureThreshold: 3 }
          { type: 'Readiness', httpGet: { path: '/actuator/health/readiness', port: 8080 }, periodSeconds: 5, timeoutSeconds: 3, failureThreshold: 3 }
        ]
      }]
      scale: { minReplicas: 2, maxReplicas: 3, rules: [{ name: 'http', http: { metadata: { concurrentRequests: '30' } } }] }
    }
  }
}
output appName string = '${prefix}-shop'
output migrationJob string = '${prefix}-migrate'
output url string = phase == 'service' ? 'https://${app!.properties.configuration.ingress.fqdn}' : ''

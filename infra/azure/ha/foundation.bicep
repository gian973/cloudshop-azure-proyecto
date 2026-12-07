targetScope = 'resourceGroup'

@minLength(3)
@maxLength(16)
param prefix string
param location string = resourceGroup().location
@secure()
param databaseAdminPassword string
@secure()
param databaseAppPassword string
@secure()
param adminPassword string
param expiresAt string
param githubRepository string = 'gian973/cloudshop-azure-proyecto'
param githubSubjectPrefix string = 'repo:${githubRepository}'
param provisionerObjectId string = ''
@minValue(1)
@maxValue(20)
param budgetUsd int = 20

var suffix = uniqueString(resourceGroup().id, prefix, location)
var tags = { project: 'cloudshop', purpose: 'academic-ha-demo', expiresAt: expiresAt }
var contributor = subscriptionResourceId('Microsoft.Authorization/roleDefinitions', 'b24988ac-6180-42a0-ab88-20f7382dd24c')

resource network 'Microsoft.Network/virtualNetworks@2023-11-01' = {
  name: '${prefix}-vnet'
  location: location
  tags: tags
  properties: {
    addressSpace: { addressPrefixes: ['10.80.0.0/16'] }
    subnets: [
      {
        name: 'containers'
        properties: {
          addressPrefix: '10.80.0.0/23'
          delegations: [{ name: 'containers', properties: { serviceName: 'Microsoft.App/environments' } }]
        }
      }
      {
        name: 'mysql'
        properties: {
          addressPrefix: '10.80.2.0/24'
          delegations: [{ name: 'mysql', properties: { serviceName: 'Microsoft.DBforMySQL/flexibleServers' } }]
        }
      }
    ]
  }
}
resource dns 'Microsoft.Network/privateDnsZones@2020-06-01' = {
  name: '${prefix}.mysql.database.azure.com'
  location: 'global'
  tags: tags
}
resource dnsLink 'Microsoft.Network/privateDnsZones/virtualNetworkLinks@2020-06-01' = {
  parent: dns
  name: '${prefix}-link'
  location: 'global'
  properties: { registrationEnabled: false, virtualNetwork: { id: network.id } }
}
resource mysql 'Microsoft.DBforMySQL/flexibleServers@2023-12-30' = {
  name: '${prefix}-mysql-${suffix}'
  location: location
  tags: tags
  sku: { name: 'Standard_D2ads_v5', tier: 'GeneralPurpose' }
  properties: {
    administratorLogin: 'cloudshop_migrator'
    administratorLoginPassword: databaseAdminPassword
    version: '8.0.21'
    storage: { storageSizeGB: 20, autoGrow: 'Enabled', autoIoScaling: 'Enabled' }
    backup: { backupRetentionDays: 7, geoRedundantBackup: 'Disabled' }
    highAvailability: { mode: 'ZoneRedundant' }
    network: {
      delegatedSubnetResourceId: '${network.id}/subnets/mysql'
      privateDnsZoneResourceId: dns.id
      publicNetworkAccess: 'Disabled'
    }
  }
  dependsOn: [dnsLink, cleanupPermission]
}
resource database 'Microsoft.DBforMySQL/flexibleServers/databases@2023-12-30' = {
  parent: mysql
  name: 'cloudshop_demo'
  properties: { charset: 'utf8mb4', collation: 'utf8mb4_unicode_ci' }
}
resource tls 'Microsoft.DBforMySQL/flexibleServers/configurations@2023-12-30' = {
  parent: mysql
  name: 'require_secure_transport'
  properties: { value: 'ON', source: 'user-override' }
}
resource registry 'Microsoft.ContainerRegistry/registries@2023-07-01' = {
  name: 'cshop${suffix}'
  location: location
  tags: tags
  sku: { name: 'Basic' }
  properties: { adminUserEnabled: false }
  dependsOn: [cleanupPermission]
}
resource identity 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: '${prefix}-runtime'
  location: location
  tags: tags
}
resource deployIdentity 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: '${prefix}-github'
  location: location
  tags: tags
}
resource federation 'Microsoft.ManagedIdentity/userAssignedIdentities/federatedIdentityCredentials@2023-01-31' = {
  parent: deployIdentity
  name: 'github-azure-ha'
  properties: {
    issuer: 'https://token.actions.githubusercontent.com'
    subject: '${githubSubjectPrefix}:environment:azure-ha'
    audiences: ['api://AzureADTokenExchange']
  }
}
resource deployPermission 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(resourceGroup().id, deployIdentity.id, 'deploy')
  properties: { principalId: deployIdentity.properties.principalId, principalType: 'ServicePrincipal', roleDefinitionId: contributor }
}
resource registryWriter 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(registry.id, deployIdentity.id, 'image-writer')
  scope: registry
  properties: {
    principalId: deployIdentity.properties.principalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', '8311e382-0749-4cb8-b61a-304f252e45ec')
  }
}
resource vault 'Microsoft.KeyVault/vaults@2023-07-01' = {
  name: 'cshop-${suffix}'
  location: location
  tags: tags
  properties: {
    tenantId: tenant().tenantId
    sku: { family: 'A', name: 'standard' }
    enableRbacAuthorization: true
    enableSoftDelete: true
    softDeleteRetentionInDays: 7
    publicNetworkAccess: 'Enabled'
  }
}
resource dbAdminSecret 'Microsoft.KeyVault/vaults/secrets@2023-07-01' = {
  parent: vault
  name: 'mysql-migration-password'
  properties: { value: databaseAdminPassword }
  dependsOn: [vaultWriter]
}
resource dbAppSecret 'Microsoft.KeyVault/vaults/secrets@2023-07-01' = {
  parent: vault
  name: 'mysql-app-password'
  properties: { value: databaseAppPassword }
  dependsOn: [vaultWriter]
}
resource adminSecret 'Microsoft.KeyVault/vaults/secrets@2023-07-01' = {
  parent: vault
  name: 'shop-admin-password'
  properties: { value: adminPassword }
  dependsOn: [vaultWriter]
}
resource vaultWriter 'Microsoft.Authorization/roleAssignments@2022-04-01' = if (!empty(provisionerObjectId)) {
  name: guid(vault.id, provisionerObjectId, 'secrets-writer')
  scope: vault
  properties: {
    principalId: provisionerObjectId
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', 'b86a8fe4-44ce-4948-aee5-eccb2c155cd7')
  }
}
resource vaultReader 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(vault.id, identity.id, 'secrets-reader')
  scope: vault
  properties: {
    principalId: identity.properties.principalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', '4633458b-17de-408a-b874-0445c86b69e6')
  }
}
resource registryReader 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(registry.id, identity.id, 'image-reader')
  scope: registry
  properties: {
    principalId: identity.properties.principalId
    principalType: 'ServicePrincipal'
    roleDefinitionId: subscriptionResourceId('Microsoft.Authorization/roleDefinitions', '7f951dda-4ed3-4680-a7ca-43fe172d538d')
  }
}
resource logs 'Microsoft.OperationalInsights/workspaces@2023-09-01' = {
  name: '${prefix}-logs'
  location: location
  tags: tags
  properties: {
    sku: { name: 'PerGB2018' }
    retentionInDays: 30
    workspaceCapping: { dailyQuotaGb: json('0.1') }
  }
  dependsOn: [cleanupPermission]
}
resource containerEnvironment 'Microsoft.App/managedEnvironments@2024-03-01' = {
  name: '${prefix}-env'
  location: location
  tags: tags
  properties: {
    zoneRedundant: true
    workloadProfiles: [{ name: 'Consumption', workloadProfileType: 'Consumption' }]
    vnetConfiguration: { infrastructureSubnetId: '${network.id}/subnets/containers', internal: false }
    appLogsConfiguration: {
      destination: 'log-analytics'
      logAnalyticsConfiguration: {
        customerId: logs.properties.customerId
        sharedKey: logs.listKeys().primarySharedKey
      }
    }
  }
}
// Financial visibility only. Azure budgets alert; they do not stop spending.
resource budget 'Microsoft.Consumption/budgets@2023-05-01' = {
  name: '${prefix}-usd-limit'
  properties: {
    category: 'Cost'
    amount: budgetUsd
    timeGrain: 'Monthly'
    timePeriod: { startDate: '${substring(expiresAt, 0, 7)}-01T00:00:00Z', endDate: '2030-12-31T00:00:00Z' }
  }
}
// An Azure-hosted timer survives closing this PC. It deletes only this demo RG.
resource cleanup 'Microsoft.Logic/workflows@2019-05-01' = {
  name: '${prefix}-expiry'
  location: location
  tags: tags
  identity: { type: 'SystemAssigned' }
  properties: {
    state: 'Enabled'
    definition: {
      '$schema': 'https://schema.management.azure.com/providers/Microsoft.Logic/schemas/2016-06-01/workflowdefinition.json#'
      contentVersion: '1.0.0.0'
      triggers: { clock: { type: 'Recurrence', recurrence: { frequency: 'Minute', interval: 5 } } }
      actions: {
        expired: {
          type: 'If'
          expression: '@greaterOrEquals(utcNow(), \'${expiresAt}\')'
          actions: {
            delete_demo: {
              type: 'Http'
              inputs: {
                method: 'DELETE'
                uri: '${environment().resourceManager}${substring(resourceGroup().id, 1)}?api-version=2021-04-01'
                authentication: { type: 'ManagedServiceIdentity', audience: environment().resourceManager }
              }
            }
          }
          else: { actions: {} }
          runAfter: {}
        }
      }
      outputs: {}
    }
  }
}
resource cleanupPermission 'Microsoft.Authorization/roleAssignments@2022-04-01' = {
  name: guid(resourceGroup().id, cleanup.id, 'cleanup')
  properties: { principalId: cleanup.identity.principalId, principalType: 'ServicePrincipal', roleDefinitionId: contributor }
}

output registryName string = registry.name
output registryServer string = registry.properties.loginServer
output environmentId string = containerEnvironment.id
output identityId string = identity.id
output vaultUri string = vault.properties.vaultUri
output databaseHost string = mysql.properties.fullyQualifiedDomainName
output databaseName string = mysql.name
output cleanupWorkflow string = cleanup.name
output expires string = expiresAt
output deployClientId string = deployIdentity.properties.clientId
output tenantId string = tenant().tenantId
output subscriptionId string = subscription().subscriptionId
output deploymentLocation string = location
output resourcePrefix string = prefix

targetScope = 'resourceGroup'

param githubRepository string
param githubSubjectPrefix string = 'repo:${githubRepository}'
param location string = resourceGroup().location

// No compute is provisioned here. The identity is separate from the expiring RG.
resource scheduler 'Microsoft.ManagedIdentity/userAssignedIdentities@2023-01-31' = {
  name: 'cloudshop-activation'
  location: location
  tags: { project: 'cloudshop', purpose: 'scheduled-academic-demo' }
}
resource federation 'Microsoft.ManagedIdentity/userAssignedIdentities/federatedIdentityCredentials@2023-01-31' = {
  parent: scheduler
  name: 'github-main'
  properties: {
    issuer: 'https://token.actions.githubusercontent.com'
    subject: '${githubSubjectPrefix}:ref:refs/heads/main'
    audiences: ['api://AzureADTokenExchange']
  }
}
output clientId string = scheduler.properties.clientId
output principalId string = scheduler.properties.principalId
output tenantId string = tenant().tenantId
output subscriptionId string = subscription().subscriptionId

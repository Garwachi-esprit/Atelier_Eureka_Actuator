/**
 * Eureka client of the meeting microservice (atelier Eureka + Observabilite).
 * Registers the instance under the name MEETING and sends a heartbeat every 30 s.
 */
const { Eureka } = require('eureka-js-client');

const createEurekaClient = (port) => {
  const host = process.env.INSTANCE_HOST || 'localhost';
  const baseUrl = `http://${host}:${port}`;

  return new Eureka({
    instance: {
      app: 'MEETING',
      instanceId: `meeting:${port}`,              // unique id per instance (port)
      hostName: host,
      ipAddr: process.env.INSTANCE_IP || '127.0.0.1',
      port: { $: Number(port), '@enabled': true },
      vipAddress: 'meeting',
      homePageUrl: `${baseUrl}/swagger-ui`,
      statusPageUrl: `${baseUrl}/info`,           // link of the instance in the Eureka dashboard
      healthCheckUrl: `${baseUrl}/health`,
      dataCenterInfo: {
        '@class': 'com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo',
        name: 'MyOwn',
      },
    },
    eureka: {
      host: process.env.EUREKA_HOST || 'localhost',
      port: Number(process.env.EUREKA_PORT || 8761),
      servicePath: '/eureka/apps/',
    },
  });
};

module.exports = { createEurekaClient };

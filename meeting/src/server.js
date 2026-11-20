const app = require('./app');
const { createEurekaClient } = require('./config/eureka');

// Read the port from the environment so several instances can run (e.g. PORT=8093 npm start)
const PORT = process.env.PORT || 8083;

app.listen(PORT, () => {
  console.log(`meeting microservice running on http://localhost:${PORT}`);
  console.log(`Swagger UI: http://localhost:${PORT}/swagger-ui`);

  // Register in Eureka once the HTTP server is listening (set EUREKA_ENABLED=false to skip)
  if (process.env.EUREKA_ENABLED === 'false') return;
  const eureka = createEurekaClient(PORT);
  eureka.start((error) => {
    if (error) console.error('Eureka registration failed:', error.message || error);
    else console.log('Registered in Eureka as MEETING');
  });

  // Unregister cleanly when the process is stopped (Ctrl+C)
  const shutdown = () => eureka.stop(() => process.exit(0));
  process.on('SIGINT', shutdown);
  process.on('SIGTERM', shutdown);
});

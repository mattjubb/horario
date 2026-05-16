package com.compute.controlplane;

import com.compute.kv.KeyValueStore;
import com.compute.kv.KeyValueStoreProvider;
import com.compute.model.InstanceRepository;
import com.compute.ocp.DeploymentOperations;
import com.compute.ocp.JobOperations;
import com.compute.ocp.OpenShiftClientFactory;
import com.compute.ocp.ResourceWatcher;
import com.compute.scheduler.DefinitionLoader;
import com.compute.scheduler.JobScheduler;
import com.compute.scheduler.SchedulerFacade;
import com.compute.scheduler.ServiceScheduler;
import com.compute.scheduler.TaskScheduler;
import com.compute.workflow.runtime.KvWorkflowInstanceStore;
import com.compute.workflow.runtime.WorkflowEngine;
import com.compute.workflows.JobDependencyResolver;
import com.compute.workflows.JobLifecycleWorkflow;
import com.compute.workflows.ServiceLifecycleWorkflow;
import com.compute.workflows.TaskLifecycleWorkflow;
import io.fabric8.kubernetes.client.KubernetesClient;

import java.nio.file.Path;

public final class ComputeBootstrap {
    private final KeyValueStore store;
    private final WorkflowEngine workflowEngine;
    private final InstanceRepository instanceRepository;
    private final DefinitionLoader definitionLoader;
    private final SchedulerFacade schedulerFacade;
    private final ServiceScheduler serviceScheduler;
    private final JobScheduler jobScheduler;
    private final TaskScheduler taskScheduler;
    private final KubernetesClient kubernetesClient;
    private final String namespace;

    public ComputeBootstrap(Path definitionsRoot) throws Exception {
        this.store = KeyValueStoreProvider.load();
        this.instanceRepository = new InstanceRepository(store);
        this.workflowEngine = new WorkflowEngine(new KvWorkflowInstanceStore(store));
        boolean dryRun = Boolean.parseBoolean(System.getenv().getOrDefault("COMPUTE_DRY_RUN", "false"));
        this.kubernetesClient = dryRun ? null : OpenShiftClientFactory.create();
        this.namespace = dryRun ? "dry-run" : OpenShiftClientFactory.namespace(kubernetesClient);

        DeploymentOperations deployments = new DeploymentOperations(kubernetesClient, namespace);
        JobOperations jobs = new JobOperations(kubernetesClient, namespace);
        JobDependencyResolver dependencyResolver = new JobDependencyResolver(instanceRepository);

        ServiceLifecycleWorkflow serviceWorkflow =
                new ServiceLifecycleWorkflow(deployments, instanceRepository);
        JobLifecycleWorkflow jobWorkflow =
                new JobLifecycleWorkflow(jobs, instanceRepository, dependencyResolver);
        TaskLifecycleWorkflow taskWorkflow =
                new TaskLifecycleWorkflow(jobs, instanceRepository);

        workflowEngine.register(ServiceLifecycleWorkflow.class, serviceWorkflow);
        workflowEngine.register(JobLifecycleWorkflow.class, jobWorkflow);
        workflowEngine.register(TaskLifecycleWorkflow.class, taskWorkflow);

        this.definitionLoader = new DefinitionLoader(store);
        Path servicesDir = definitionsRoot.resolve("services");
        Path jobsDir = definitionsRoot.resolve("jobs");
        definitionLoader.loadServices(servicesDir);
        definitionLoader.loadJobs(jobsDir);

        this.serviceScheduler = new ServiceScheduler(workflowEngine, definitionLoader, instanceRepository, namespace);
        this.jobScheduler = new JobScheduler(workflowEngine, definitionLoader, instanceRepository,
                jobs, dependencyResolver, namespace);
        this.taskScheduler = new TaskScheduler(workflowEngine, instanceRepository, namespace);

        this.schedulerFacade = new SchedulerFacade();
        schedulerFacade.register(serviceScheduler);
        schedulerFacade.register(jobScheduler);
        schedulerFacade.register(taskScheduler);

        if (kubernetesClient != null) {
            new ResourceWatcher(kubernetesClient, namespace, store).start();
        }
    }

    public KeyValueStore store() {
        return store;
    }

    public WorkflowEngine workflowEngine() {
        return workflowEngine;
    }

    public InstanceRepository instanceRepository() {
        return instanceRepository;
    }

    public DefinitionLoader definitionLoader() {
        return definitionLoader;
    }

    public SchedulerFacade schedulerFacade() {
        return schedulerFacade;
    }

    public TaskScheduler taskScheduler() {
        return taskScheduler;
    }

    public KubernetesClient kubernetesClient() {
        return kubernetesClient;
    }

    public void shutdown() {
        jobScheduler.shutdown();
        workflowEngine.shutdown();
        if (kubernetesClient != null) {
            kubernetesClient.close();
        }
    }
}

// 4: 17 AM

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

enum JobStatus {
	PENDING, CANCELLED, RUNNING, COMPLETED, FAILED
}

class Job {
	int jobId;
	String payload;
	int lastUpdatedAt;
	int createdAt;
	JobStatus status;
	int priority;
	Integer workerId;
	int leaseExpiresAt;
	int leaseCount;

	public Job(int jobId, String payload, int timestamp) {
		this.jobId = jobId;
		this.payload = payload;
		this.lastUpdatedAt = timestamp;
		this.createdAt = timestamp;
		this.leaseExpiresAt = Integer.MAX_VALUE;
		this.leaseCount = 0;
		this.status = JobStatus.PENDING;
	}

	public Job(int jobId, String payload, int timestamp, int priority) {
		this.jobId = jobId;
		this.payload = payload;
		this.lastUpdatedAt = timestamp;
		this.createdAt = timestamp;
		this.priority = priority;
		this.leaseExpiresAt = Integer.MAX_VALUE;
		this.leaseCount = 0;
		this.status = JobStatus.PENDING;
	}

	public Map<String, String> getJobDict() {
		Map<String, String> jobDict = new HashMap<>();
		jobDict.put("jobId", String.valueOf(jobId));
		jobDict.put("payload", this.payload);
		jobDict.put("status", this.status.name());
		jobDict.put("priority", String.valueOf(this.priority));
		return jobDict;
	}

	public void setStatus(JobStatus newStatus) {
		this.status = newStatus;
	}

	public void setWorkerId(int workerId, int timestamp) {
		this.lastUpdatedAt = timestamp;
		this.workerId = workerId;
	}

	public void clearWorkerId() {
		this.workerId = null;
	}

	public JobStatus getStatus() {
		return this.status;
	}

	public int getWorkerId() {
		return this.workerId;
	}

	public void setLeaseExpiresAt(int leaseExpiresAt) {
		this.leaseExpiresAt = leaseExpiresAt;
	}

	public void incrementLeaseCount() {
		this.leaseCount++;
	}

	public int getLeaseCount() {
		return this.leaseCount;
	}

	public int getLeaseExpiresAt() {
		return this.leaseExpiresAt;
	}

	public void setLastUpdatedAt(int timestamp) {
		this.lastUpdatedAt = timestamp;
	}
}

class JobService {
	Map<Integer, Job> jobMap = new HashMap<>();
	PriorityQueue<Job> jobQueue = new PriorityQueue<>(Comparator.comparingInt((Job j) -> j.priority).reversed().thenComparingInt((Job j) -> j.createdAt).thenComparing((Job j) -> j.jobId));
	List<Job> runningJobs = new ArrayList<>();

	public boolean createJob(int jobId, String payload, int timestamp) {
		Job existingJob = jobMap.get(jobId);
		if(existingJob != null) {
			return false;
		}
		Job newJob = new Job(jobId, payload, timestamp);
		jobMap.put(jobId, newJob);
		jobQueue.add(newJob);
		return true;
	}

	public boolean createJob(int jobId, String payload, int timestamp, int priority) {
		Job existingJob = jobMap.get(jobId);
		if(existingJob != null) {
			return false;
		}
		Job newJob = new Job(jobId, payload, timestamp, priority);
		jobMap.put(jobId, newJob);
		jobQueue.add(newJob);
		return true;
	}

	public Map<String, String> getJob(int jobId) {
		Job job = jobMap.get(jobId);
		if(job == null) {
			return null;
		}
		return job.getJobDict();
	}

	public boolean cancelJob(int jobId) {
		Job job = jobMap.get(jobId);
		if(job == null || job.status != JobStatus.PENDING) {
			return false;
		}
		job.setStatus(JobStatus.CANCELLED);
		jobQueue.remove(job);
		return true;
	}

	public Map<String, String> leaseNextJob(int workerId, int timestamp, int leaseDuration) {
		if(jobQueue.isEmpty()) {
			return null;
		}
		Job job = jobQueue.poll();
		if(job == null) {
			return null;
		}
		job.setStatus(JobStatus.RUNNING);
		job.setWorkerId(workerId, timestamp);
		job.setLeaseExpiresAt(timestamp + leaseDuration);
		job.incrementLeaseCount();
		runningJobs.add(job);
		return job.getJobDict();
	}

	public boolean completeJob(int jobId, int workerId, int timestamp) {
		Job job = jobMap.get(jobId);
		if(job == null) {
			return false;
		}
		if(!JobStatus.RUNNING.equals(job.getStatus()) || job.getWorkerId() != workerId || job.getLeaseExpiresAt() >= timestamp) {
			return false;
		}
		job.setStatus(JobStatus.COMPLETED);
		runningJobs.remove(job);
		return true;
	}

	public int failOrExpireJobs(int timestamp, int maxRetries) {
		int failedOrExpiredJobCount = 0;
		var itr = runningJobs.iterator();
		while(itr.hasNext()) {
			Job job = itr.next();
			if(job.getLeaseExpiresAt() > timestamp) {
				continue;
			}
			job.clearWorkerId();
			job.setLastUpdatedAt(timestamp);
			itr.remove();
			if(job.getLeaseCount() >= maxRetries) {
				job.setStatus(JobStatus.FAILED);
			} else {
				job.setStatus(JobStatus.PENDING);
				jobQueue.add(job);
			}
		}
		return failedOrExpiredJobCount;
	}
}

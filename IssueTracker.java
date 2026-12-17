import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

enum IssueStatus {
	OPEN, IN_PROGRESS, CLOSED;
}

class Issue {
	String issueId;
	String title;
	int priority;
	IssueStatus status;
	String assignee;
	long expiresAt;
	long lastUpdatedAt;
	TreeMap<Long, Issue> history = new TreeMap<>();

	public Issue(long timestamp, String issueId, String title, int priority) {
		this.issueId = issueId;
		this.title = title;
		this.priority = priority;
		this.status = IssueStatus.OPEN;
		this.assignee = null;
		this.expiresAt = Integer.MAX_VALUE;
		this.lastUpdatedAt = timestamp;
		history.put(timestamp, new Issue(this));
	}

	public Issue(long timestamp, String issueId, String title, int priority, long expiresAt) {
		this.issueId = issueId;
		this.title = title;
		this.priority = priority;
		this.status = IssueStatus.OPEN;
		this.assignee = null;
		this.expiresAt = expiresAt;
		this.lastUpdatedAt = timestamp;
		history.put(timestamp, new Issue(this));
	}

	private Issue(Issue issue) {
		this.issueId = issue.issueId;
		this.title = issue.title;
		this.priority = issue.priority;
		this.status = issue.status;
		this.assignee = issue.assignee;
		this.expiresAt = issue.expiresAt;
		this.lastUpdatedAt = issue.lastUpdatedAt;
	}

	public String getId() {
		return this.issueId;
	}

	public IssueStatus getStatus() {
		return this.status;
	}

	public boolean setStatus(long timestamp, IssueStatus status) {
		this.status = status;
		this.lastUpdatedAt = timestamp;
		history.put(timestamp, new Issue(this));
		return true;
	}

	public boolean setAssignee(long timestamp, String assignee) {
		this.assignee = assignee;
		this.lastUpdatedAt = timestamp;
		history.put(timestamp, new Issue(this));
		return true;
	}

	public String getAssignee() {
		return this.assignee;
	}

	public int getPriority() {
		return this.priority;
	}

	public long getExpiresAt() {
		return this.expiresAt;
	}

	public long getLastUpdatedAt() {
		return this.lastUpdatedAt;
	}

	public boolean setPriority(long timestamp, int priority) {
		if(priority < 1 || priority > 5) {
			return false;
		}
		this.priority = priority;
		this.lastUpdatedAt = timestamp;
		history.put(timestamp, new Issue(this));
		return true;
	}

	public boolean rollback(long timestamp, long targetTimestamp) {
		Map.Entry<Long, Issue> snapshotEntry = history.floorEntry(targetTimestamp);
		if(snapshotEntry == null) {
			return false;
		}
		Issue snapshot = snapshotEntry.getValue();
		this.title = snapshot.title;
		this.priority = snapshot.priority;
		this.status = snapshot.status;
		this.assignee = snapshot.assignee;
		this.lastUpdatedAt = timestamp;
		history.put(timestamp, new Issue(this));
		return true;
	}

	@Override
	public String toString() {
		return this.issueId + ":" + this.title + ":" + this.status + ":" + this.priority;
	}
}

class IssueService {
	Map<String, Issue> issuesMap = new HashMap<>();
	List<Issue> expiredIssues = new ArrayList<>();
	static final Map<IssueStatus, Set<IssueStatus>> validIssueStatusTransitionMap = new HashMap<>();

	// static {
	// 	HashSet<IssueStatus> validStatusFromOpen = new HashSet<>();
	// 	validStatusFromOpen.add(IssueStatus.IN_PROGRESS);
	// 	validStatusFromOpen.add(IssueStatus.CLOSED);
	// 	validIssueStatusTransitionMap.put(IssueStatus.OPEN, validStatusFromOpen);

	// 	HashSet<IssueStatus> validStatusFromInProgress = new HashSet<>();
	// 	validStatusFromInProgress.add(IssueStatus.CLOSED);
	// 	validIssueStatusTransitionMap.put(IssueStatus.IN_PROGRESS, validStatusFromInProgress);


	// 	validIssueStatusTransitionMap.put(IssueStatus.CLOSED, new HashSet<>());
	// }

	public boolean createIssue(long timestamp, String issueId, String title, int priority) {
		cleanupExpiredIssue(timestamp);
		if(issuesMap.keySet().contains(issueId)) {
			System.out.println("Duplicate Issue Id");
			return false;
		}
		if(priority < 1 || priority > 5) {
			System.out.println("Invalid priority");
			return false;
		}
		Issue newIssue = new Issue(timestamp, issueId, title, priority);
		issuesMap.put(issueId, newIssue);
		return true;
	}

	public boolean updateStatus(long timestamp, String issueId, String newStatusString) {
		cleanupExpiredIssue(timestamp);
		Issue existingIssue = issuesMap.get(issueId);
		if(existingIssue == null) {
			System.out.println("Invalid Issue Id");
			return false;
		}
		IssueStatus newStatus = IssueStatus.valueOf(newStatusString);
		// if(!validIssueStatusTransitionMap.get(existingIssue.getStatus()).contains(newStatus)) {
		// 	System.out.println("Invalid Issue status transition");
		// 	return false;
		// }
		existingIssue.setStatus(timestamp, newStatus);
		return true;
	}

	public String getIssue(long timestamp, String issueId) {
		cleanupExpiredIssue(timestamp);
		Issue existingIssue = issuesMap.get(issueId);
		if(existingIssue == null) {
			System.out.println("Invalid Issue Id");
			return "";
		}
		return existingIssue.toString();
	}

	public boolean assignIssue(long timestamp, String issueId, String assignee) {
		cleanupExpiredIssue(timestamp);
		Issue existingIssue = issuesMap.get(issueId);
		if(existingIssue == null) {
			System.out.println("Invalid Issue Id");
			return false;
		}
		existingIssue.setAssignee(timestamp, assignee);
		return true;
	}

	public List<String> getIssuesByStatus(long timestamp, String statusString) {
		cleanupExpiredIssue(timestamp);
		IssueStatus status = IssueStatus.valueOf(statusString);
		List<Issue> issueList = new ArrayList<>();
		for(Issue issue: issuesMap.values()) {
			if(issue.getStatus().equals(status)) {
				issueList.add(issue);
			}
		}
		issueList.sort(Comparator.comparingInt((Issue i) -> i.getPriority()).thenComparing((Issue i) -> i.getId()));
		List<String> issueIdList = new ArrayList<>();
		for(Issue issue: issueList) {
			issueIdList.add(issue.getId());
		}
		return issueIdList;
	}

	public List<String> getAssigneeWorkload(long timestamp, String assignee) {
		cleanupExpiredIssue(timestamp);
		List<Issue> issueList = new ArrayList<>();
		if(assignee == null) {
			System.out.println("Invalid assignee");
			return new ArrayList<>();
		}
		for(Issue issue: issuesMap.values()) {
			if(assignee.equals(issue.getAssignee()) && issue.getStatus() != IssueStatus.CLOSED) {
				issueList.add(issue);
			}
		}
		issueList.sort(Comparator.comparingInt((Issue i) -> i.getPriority()).thenComparing((Issue i) -> i.getId()));
		List<String> issueStringList = new ArrayList<>();
		for(Issue issue: issueList) {
			issueStringList.add(issue.getId() + ":" + issue.getPriority() + ":" + issue.getStatus());
		}
		return issueStringList;
	}

	public boolean createExpiringIssue(long timestamp, String issueId, String title, int priority, long ttl) {
		if(ttl <= 0) {
			System.out.println("Invalid ttl");
			return false;
		}
		cleanupExpiredIssue(timestamp);
		Issue existingIssue = issuesMap.get(issueId);
		if(existingIssue != null) {
			System.out.println("Invalid Issue Id");
			return false;
		}
		Issue newIssue = new Issue(timestamp, issueId, title, priority, timestamp + ttl);
		issuesMap.put(issueId, newIssue);
		return true;
	}

	public List<String> getStaleIssues(long timestamp, int maxIdleDuration) {
		cleanupExpiredIssue(timestamp);
		List<Issue> issueList = new ArrayList<>();
		for(Issue issue: issuesMap.values()) {
			if(issue.getStatus() != IssueStatus.CLOSED && timestamp - issue.getLastUpdatedAt() >= maxIdleDuration) {
				issueList.add(issue);
			}
		}
		issueList.sort(Comparator.comparingInt((Issue i) -> i.getPriority()).thenComparing((Issue i) -> i.getId()));
		List<String> issueIdList = new ArrayList<>();
		for(Issue issue: issueList) {
			issueIdList.add(issue.getId());
		}
		return issueIdList;
	}

	public boolean rollbackIssue(long timestamp, String issueId, int targetTimestamp) {
		cleanupExpiredIssue(timestamp);
		Issue existingIssue = issuesMap.get(issueId);
		if(existingIssue == null) {
			System.out.println("Invalid Issue Id");
			return false;
		}
		return existingIssue.rollback(timestamp, targetTimestamp);
	}

	public int escalateIssues(long timestamp, int minIdleDuration) {
		cleanupExpiredIssue(timestamp);
		int numOfEscalatedIssues = 0;
		for(Issue issue: issuesMap.values()) {
			if(timestamp - issue.getLastUpdatedAt() >= minIdleDuration && issue.getStatus() != IssueStatus.CLOSED) {
				issue.setPriority(timestamp, Math.max(1, issue.getPriority() - 1));
				numOfEscalatedIssues++;
			}
		}
		return numOfEscalatedIssues;
	}

	private void cleanupExpiredIssue(long timestamp) {
		Iterator<Map.Entry<String, Issue>> itr = issuesMap.entrySet().iterator();
		while(itr.hasNext()) {
			Map.Entry<String, Issue> issue = itr.next();
			if(issue.getValue().getExpiresAt() <= timestamp) {
				itr.remove();
				expiredIssues.add(issue.getValue());
			}
		}
		return;
	}
}

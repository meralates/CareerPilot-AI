import SkillsTab from '@/features/profile/SkillsTab'

export default function CareerDevelopmentPage() {
  return (
    <div className="space-y-6">
      <div>
        <h1 className="text-2xl font-semibold text-foreground">Career Development</h1>
        <p className="text-sm text-muted-foreground">
          Track your skill levels and learning goals. AI-generated roadmaps and interview
          preparation arrive in a later sprint.
        </p>
      </div>
      <SkillsTab />
    </div>
  )
}
